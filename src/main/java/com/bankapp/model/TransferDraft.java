package com.bankapp.model;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public final class TransferDraft {
    private final long beneficiaryId;
    private final String recipient;
    private final BigDecimal amount;
    private final String reference = UUID.randomUUID().toString();
    private final Instant expires = Instant.now().plusSeconds(300);

    public TransferDraft(long beneficiaryId, String recipient, BigDecimal amount) {
        this.beneficiaryId = beneficiaryId;
        this.recipient = recipient;
        this.amount = amount;
    }

    public long getBeneficiaryId() { return beneficiaryId; }
    public String getRecipient() { return recipient; }
    public BigDecimal getAmount() { return amount; }
    public String getReference() { return reference; }
    public boolean expired() { return Instant.now().isAfter(expires); }
}
