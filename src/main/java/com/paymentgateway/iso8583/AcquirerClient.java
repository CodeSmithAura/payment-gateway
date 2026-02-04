package com.paymentgateway.iso8583;

import lombok.extern.slf4j.Slf4j;
import org.jpos.iso.ISOException;
import org.jpos.iso.ISOMsg;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.Arrays;

@Slf4j
@Component
public class AcquirerClient {

    @Value("${acquirer.host:localhost}")
    private String acquirerHost;

    @Value("${acquirer.port:8583}")
    private int acquirerPort;

    @Value("${acquirer.timeout:30000}")
    private int timeout;

    @Value("${acquirer.max-retries:3}")
    private int maxRetries;

    private final ISO8583MessageBuilder messageBuilder;

    public AcquirerClient(ISO8583MessageBuilder messageBuilder) {
        this.messageBuilder = messageBuilder;
    }

    public ISOMsg sendMessage(ISOMsg request, String correlationId) throws ISOException, IOException {
        int attempt = 0;
        Exception lastException = null;

        while (attempt < maxRetries) {
            try {
                log.info("Sending ISO message to acquirer. Correlation ID: {}, Attempt: {}", 
                         correlationId, attempt + 1);
                
                return doSendMessage(request, correlationId);
                
            } catch (SocketTimeoutException e) {
                lastException = e;
                attempt++;
                log.warn("Timeout occurred for correlation ID: {}. Attempt: {}/{}", 
                         correlationId, attempt, maxRetries);
                
                if (attempt < maxRetries) {
                    try {
                        Thread.sleep(1000 * attempt); // Exponential backoff
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new IOException("Interrupted during retry backoff", ie);
                    }
                }
            } catch (IOException e) {
                lastException = e;
                attempt++;
                log.error("IO error for correlation ID: {}. Attempt: {}/{}", 
                          correlationId, attempt, maxRetries, e);
                
                if (attempt < maxRetries) {
                    try {
                        Thread.sleep(1000 * attempt);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw new IOException("Interrupted during retry backoff", ie);
                    }
                }
            }
        }

        throw new IOException("Failed after " + maxRetries + " attempts", lastException);
    }

    private ISOMsg doSendMessage(ISOMsg request, String correlationId) throws ISOException, IOException {
        try (Socket socket = new Socket(acquirerHost, acquirerPort)) {
            socket.setSoTimeout(timeout);
            
            // Pack the message
            byte[] packedMsg = messageBuilder.packMessage(request);
            
            // Create length header (2 bytes, big-endian)
            byte[] lengthHeader = new byte[2];
            lengthHeader[0] = (byte) ((packedMsg.length >> 8) & 0xFF);
            lengthHeader[1] = (byte) (packedMsg.length & 0xFF);
            
            // Send message
            OutputStream out = socket.getOutputStream();
            out.write(lengthHeader);
            out.write(packedMsg);
            out.flush();
            
            log.debug("Sent message. Correlation ID: {}, Length: {}", correlationId, packedMsg.length);
            
            // Read response
            InputStream in = socket.getInputStream();
            
            // Read length header
            byte[] respLengthHeader = new byte[2];
            int bytesRead = in.read(respLengthHeader);
            if (bytesRead != 2) {
                throw new IOException("Failed to read response length header");
            }
            
            int responseLength = ((respLengthHeader[0] & 0xFF) << 8) | (respLengthHeader[1] & 0xFF);
            
            // Read response body
            byte[] responseData = new byte[responseLength];
            int totalRead = 0;
            while (totalRead < responseLength) {
                int read = in.read(responseData, totalRead, responseLength - totalRead);
                if (read == -1) {
                    throw new IOException("Unexpected end of stream");
                }
                totalRead += read;
            }
            
            log.debug("Received response. Correlation ID: {}, Length: {}", correlationId, responseLength);
            
            // Parse response
            return messageBuilder.parseResponse(responseData);
        }
    }

    public boolean isAvailable() {
        try (Socket socket = new Socket(acquirerHost, acquirerPort)) {
            socket.setSoTimeout(5000);
            return true;
        } catch (IOException e) {
            log.warn("Acquirer connection check failed: {}", e.getMessage());
            return false;
        }
    }
}
