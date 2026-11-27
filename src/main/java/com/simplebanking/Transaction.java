package com.simplebanking;

import java.math.BigDecimal;

/** A record of one successful money operation. No setters keep history unchanged. */
public class Transaction {
    private int transactionId;
    private String transactionType;
    private int fromAccountNumber;
    private int toAccountNumber;
    private BigDecimal amount;
    private String dateTime;

    public Transaction(int transactionId, String transactionType, int fromAccountNumber,
                       int toAccountNumber, BigDecimal amount, String dateTime) {
        this.transactionId = transactionId;
        this.transactionType = transactionType;
        this.fromAccountNumber = fromAccountNumber;
        this.toAccountNumber = toAccountNumber;
        this.amount = amount;
        this.dateTime = dateTime;
    }

    public int getTransactionId() { return transactionId; }
    public String getTransactionType() { return transactionType; }
    public int getFromAccountNumber() { return fromAccountNumber; }
    public int getToAccountNumber() { return toAccountNumber; }
    public BigDecimal getAmount() { return amount; }
    public String getDateTime() { return dateTime; }
}
