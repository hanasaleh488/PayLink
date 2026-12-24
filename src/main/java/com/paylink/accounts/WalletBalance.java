package com.paylink.accounts;

import java.math.BigDecimal;

public record WalletBalance(Long walletId, String currency, BigDecimal available, BigDecimal held) {
}
