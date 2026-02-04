package com.paymentgateway.iso8583;

import org.jpos.iso.ISOException;
import org.jpos.iso.ISOMsg;
import org.jpos.iso.packager.GenericPackager;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;

@Component
public class ISO8583MessageBuilder {

    private final GenericPackager packager;
    private static final SimpleDateFormat DATE_FORMAT = new SimpleDateFormat("MMddHHmmss");
    private static final SimpleDateFormat STAN_FORMAT = new SimpleDateFormat("HHmmss");

    public ISO8583MessageBuilder() throws ISOException, IOException {
        InputStream is = getClass().getClassLoader().getResourceAsStream("iso8583.xml");
        if (is == null) {
            throw new IOException("iso8583.xml configuration not found");
        }
        this.packager = new GenericPackager(is);
    }

    public ISOMsg buildAuthorizationRequest(String correlationId, String cardNumber,
                                           String amount, String currency,
                                           String merchantId, String terminalId) throws ISOException {
        ISOMsg msg = new ISOMsg();
        msg.setPackager(packager);
        msg.setMTI("0100"); // Authorization request

        // Field 2: Primary Account Number (PAN)
        msg.set(2, cardNumber);

        // Field 3: Processing Code (00 = purchase)
        msg.set(3, "000000");

        // Field 4: Amount
        msg.set(4, String.format("%012d", Long.parseLong(amount)));

        // Field 7: Transmission Date & Time
        msg.set(7, DATE_FORMAT.format(new Date()));

        // Field 11: System Trace Audit Number (STAN)
        msg.set(11, STAN_FORMAT.format(new Date()));

        // Field 12: Local Transaction Time
        msg.set(12, new SimpleDateFormat("HHmmss").format(new Date()));

        // Field 13: Local Transaction Date
        msg.set(13, new SimpleDateFormat("MMdd").format(new Date()));

        // Field 18: Merchant Category Code
        msg.set(18, "5999");

        // Field 22: Point of Service Entry Mode
        msg.set(22, "051");

        // Field 25: Point of Service Condition Code
        msg.set(25, "00");

        // Field 32: Acquiring Institution ID
        msg.set(32, "123456");

        // Field 37: Retrieval Reference Number (Correlation ID)
        msg.set(37, correlationId);

        // Field 41: Card Acceptor Terminal ID
        msg.set(41, terminalId);

        // Field 42: Card Acceptor ID
        msg.set(42, merchantId);

        // Field 49: Currency Code
        msg.set(49, currency);

        return msg;
    }

    public ISOMsg buildReversalRequest(String correlationId, String originalStan,
                                      String amount, String authCode) throws ISOException {
        ISOMsg msg = new ISOMsg();
        msg.setPackager(packager);
        msg.setMTI("0400"); // Reversal request

        // Field 3: Processing Code
        msg.set(3, "000000");

        // Field 4: Amount
        msg.set(4, String.format("%012d", Long.parseLong(amount)));

        // Field 7: Transmission Date & Time
        msg.set(7, DATE_FORMAT.format(new Date()));

        // Field 11: STAN
        msg.set(11, STAN_FORMAT.format(new Date()));

        // Field 37: Retrieval Reference Number
        msg.set(37, correlationId);

        // Field 38: Authorization Code
        if (authCode != null) {
            msg.set(38, authCode);
        }

        // Field 90: Original Data Elements (Original MTI + STAN + Date)
        msg.set(90, "0100" + originalStan + new SimpleDateFormat("MMddHHmmss").format(new Date()));

        return msg;
    }

    public ISOMsg parseResponse(byte[] response) throws ISOException {
        ISOMsg msg = new ISOMsg();
        msg.setPackager(packager);
        msg.unpack(response);
        return msg;
    }

    public byte[] packMessage(ISOMsg msg) throws ISOException {
        return msg.pack();
    }

    public String getResponseCode(ISOMsg msg) throws ISOException {
        return msg.getString(39);
    }

    public String getAuthorizationCode(ISOMsg msg) throws ISOException {
        return msg.getString(38);
    }
}
