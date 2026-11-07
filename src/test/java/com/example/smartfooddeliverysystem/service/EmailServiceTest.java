package com.example.smartfooddeliverysystem.service;

import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Transport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmailServiceTest {
    private static final String SENDER = "orders@example.test";
    private static final String CUSTOMER = "sameera@example.test";
    private EmailService service;

    @BeforeEach
    void setUp() {
        service = new EmailService(SENDER, "test-password");
    }

    @Test
    void testSendEmailPassesComposedMessageToTransport() throws Exception {
        try (var transport = mockStatic(Transport.class)) {
            var message = ArgumentCaptor.forClass(Message.class);

            service.sendEmail(CUSTOMER, "Order confirmed (#100)", "Your order is confirmed.");

            transport.verify(() -> Transport.send(message.capture()));
            Message sent = message.getValue();
            assertEquals(SENDER, sent.getFrom()[0].toString());
            assertEquals(CUSTOMER, sent.getRecipients(Message.RecipientType.TO)[0].toString());
            assertEquals("Order confirmed (#100)", sent.getSubject());
            assertEquals("Your order is confirmed.", sent.getContent());
            var authentication = sent.getSession()
                    .requestPasswordAuthentication(null, 587, "smtp", "", SENDER);
            assertEquals(SENDER, authentication.getUserName());
            assertEquals("test-password", authentication.getPassword());
        }
    }

    @Test
    void testSendEmailWrapsTransportFailure() {
        var failure = new MessagingException("SMTP unavailable");
        try (var transport = mockStatic(Transport.class)) {
            transport.when(() -> Transport.send(any(Message.class))).thenThrow(failure);

            var error = assertThrows(RuntimeException.class,
                    () -> service.sendEmail(CUSTOMER, "Order delivered", "Your order arrived."));

            assertSame(failure, error.getCause());
        }
    }
}
