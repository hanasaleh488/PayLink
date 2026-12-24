package com.paylink.accounts;

import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

/**
 * Public interface of the wallet. Every operation writes balanced entries: whatever leaves one
 * wallet arrives in another, so the sum of the whole ledger is always zero.
 */
@Service
public class WalletService {

    static final String CASH_IN = "CASH_IN";
    static final String BILLER_CLEARING = "BILLER_CLEARING";
    static final String FEE_INCOME = "FEE_INCOME";

    /** Simulated card token that the simulated bank always declines. */
    public static final String DECLINED_CARD = "tok_declined";

    private final WalletRepository walletRepository;
    private final LedgerEntryRepository ledgerRepository;
    private final LedgerService ledger;
    private final TopUpRepository topUpRepository;
    private final Clock clock;

    public WalletService(WalletRepository walletRepository, LedgerEntryRepository ledgerRepository,
                         LedgerService ledger, TopUpRepository topUpRepository, Clock clock) {
        this.walletRepository = walletRepository;
        this.ledgerRepository = ledgerRepository;
        this.ledger = ledger;
        this.topUpRepository = topUpRepository;
        this.clock = clock;
    }

    // ---------- Reading ----------

    @Transactional(readOnly = true)
    public WalletBalance getBalance(Long userId) {
        Wallet wallet = walletRepository.findByUserId(userId).orElseThrow(WalletService::walletNotFound);
        return balanceOf(wallet);
    }

    @Transactional(readOnly = true)
    public List<LedgerEntry> getTransactions(Long userId) {
        Wallet wallet = walletRepository.findByUserId(userId).orElseThrow(WalletService::walletNotFound);
        return ledgerRepository.findTop200ByWalletIdOrderByEntryIdDesc(wallet.getWalletId());
    }

    private WalletBalance balanceOf(Wallet wallet) {
        return new WalletBalance(wallet.getWalletId(), wallet.getCurrency(),
                ledgerRepository.sumAvailable(wallet.getWalletId()),
                ledgerRepository.sumHeld(wallet.getWalletId()));
    }

    // ---------- Top-up ----------

    @Transactional
    public WalletBalance topUpByCard(Long userId, BigDecimal amount, String cardToken, String idempotencyKey) {
        Wallet wallet = lockWallet(userId);
        if (isRepeatedTopUp(userId, null, amount, idempotencyKey)) {
            return balanceOf(wallet);
        }
        if (DECLINED_CARD.equals(cardToken)) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "The card was declined");
        }
        topUpRepository.save(new TopUp(userId, null, amount, "CARD", idempotencyKey, clock.instant()));
        String actor = "user:" + userId;
        ledger.postAvailable(systemWallet(CASH_IN), null, LedgerEntryType.TOP_UP,
                amount.negate(), "Card top-up received", actor);
        ledger.postAvailable(wallet.getWalletId(), null, LedgerEntryType.TOP_UP, amount, "Card top-up", actor);
        return balanceOf(wallet);
    }

    /** The customer hands cash to the agent; the agent's wallet pays the customer's wallet. */
    @Transactional
    public WalletBalance topUpByAgent(Long agentId, Long customerId, BigDecimal amount, String idempotencyKey) {
        // Lock order is always customer first, then agent, so two requests can never deadlock.
        Wallet customerWallet = lockWallet(customerId);
        Wallet agentWallet = lockWallet(agentId);
        if (isRepeatedTopUp(customerId, agentId, amount, idempotencyKey)) {
            return balanceOf(agentWallet);
        }
        if (ledgerRepository.sumAvailable(agentWallet.getWalletId()).compareTo(amount) < 0) {
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_CONTENT, "The agent wallet balance is too low");
        }
        topUpRepository.save(new TopUp(customerId, agentId, amount, "AGENT_CASH", idempotencyKey, clock.instant()));
        String actor = "agent:" + agentId;
        ledger.postAvailable(agentWallet.getWalletId(), null, LedgerEntryType.TOP_UP,
                amount.negate(), "Cash top-up for customer " + customerId, actor);
        ledger.postAvailable(customerWallet.getWalletId(), null, LedgerEntryType.TOP_UP,
                amount, "Cash top-up at agent " + agentId, actor);
        return balanceOf(agentWallet);
    }

    private boolean isRepeatedTopUp(Long userId, Long agentId, BigDecimal amount, String idempotencyKey) {
        Optional<TopUp> existing = topUpRepository.findByUserIdAndIdempotencyKey(userId, idempotencyKey);
        if (existing.isPresent() && !existing.get().isSameRequest(agentId, amount)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Idempotency key was already used for a different request");
        }
        return existing.isPresent();
    }

    // ---------- Payment money movements (called by Payment Processing only) ----------

    /** Locks the wallet until the current transaction ends. */
    @Transactional(propagation = Propagation.MANDATORY)
    public Wallet lockWallet(Long userId) {
        Wallet wallet = walletRepository.findWithLockByUserId(userId).orElseThrow(WalletService::walletNotFound);
        if (!"ACTIVE".equals(wallet.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Wallet is not active");
        }
        return wallet;
    }

    /** The caller must already hold the wallet lock. Returns false when the balance is too low. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean hold(Long walletId, Long paymentId, BigDecimal total, String actor) {
        if (ledgerRepository.sumAvailable(walletId).compareTo(total) < 0) {
            return false;
        }
        ledger.post(walletId, paymentId, LedgerEntryType.HOLD, total.negate(), total, "Money held for payment", actor);
        return true;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void release(Long walletId, Long paymentId, BigDecimal total, String reason, String actor) {
        ledger.post(walletId, paymentId, LedgerEntryType.RELEASE, total, total.negate(),
                shorten("Hold released: " + reason), actor);
    }

    /** Turns the hold into a final charge: the bill amount is owed to the biller, the fee is income. */
    @Transactional(propagation = Propagation.MANDATORY)
    public void capture(Long walletId, Long paymentId, BigDecimal amount, BigDecimal fee, String actor) {
        ledger.post(walletId, paymentId, LedgerEntryType.CAPTURE, new BigDecimal("0.00"),
                amount.add(fee).negate(), "Payment charged", actor);
        ledger.postAvailable(systemWallet(BILLER_CLEARING), paymentId, LedgerEntryType.CAPTURE,
                amount, "Owed to biller", actor);
        ledger.postAvailable(systemWallet(FEE_INCOME), paymentId, LedgerEntryType.CAPTURE,
                fee, "Service fee earned", actor);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void payCommission(Long agentId, Long paymentId, BigDecimal commission, String actor) {
        Wallet agentWallet = walletRepository.findByUserId(agentId).orElseThrow(WalletService::walletNotFound);
        ledger.postAvailable(systemWallet(FEE_INCOME), paymentId, LedgerEntryType.COMMISSION,
                commission.negate(), "Commission paid to agent " + agentId, actor);
        ledger.postAvailable(agentWallet.getWalletId(), paymentId, LedgerEntryType.COMMISSION,
                commission, "Agent commission", actor);
    }

    /** Refund of a completed payment, after support approved it (FR-27). */
    @Transactional(propagation = Propagation.MANDATORY)
    public void refund(Long walletId, Long paymentId, BigDecimal amount, BigDecimal fee, String reason, String actor) {
        ledger.postAvailable(systemWallet(BILLER_CLEARING), paymentId, LedgerEntryType.REFUND,
                amount.negate(), "Refund of bill amount", actor);
        ledger.postAvailable(systemWallet(FEE_INCOME), paymentId, LedgerEntryType.REFUND,
                fee.negate(), "Refund of service fee", actor);
        ledger.postAvailable(walletId, paymentId, LedgerEntryType.REFUND,
                amount.add(fee), shorten("Refund: " + reason), actor);
    }

    private Long systemWallet(String code) {
        return walletRepository.findBySystemCode(code)
                .orElseThrow(() -> new IllegalStateException("Missing system wallet " + code))
                .getWalletId();
    }

    private static String shorten(String text) {
        return text.length() > 300 ? text.substring(0, 300) : text;
    }

    private static ResponseStatusException walletNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Wallet not found");
    }
}
