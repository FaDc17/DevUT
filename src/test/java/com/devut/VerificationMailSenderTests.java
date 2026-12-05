package com.devut;

import com.devut.service.VerificationMailSender;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VerificationMailSenderTests {
    @Test void sendsCodeToRequestedMailbox() {
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        JavaMailSender smtp = mock(JavaMailSender.class);
        when(provider.getIfAvailable()).thenReturn(smtp);
        new VerificationMailSender(provider, "devut@example.com", true).send("ana@outlook.com", "012345");
        ArgumentCaptor<SimpleMailMessage> capture = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(smtp).send(capture.capture());
        assertArrayEquals(new String[]{"ana@outlook.com"}, capture.getValue().getTo());
        assertEquals("devut@example.com", capture.getValue().getFrom());
        assertTrue(capture.getValue().getText().contains("012345"));
    }

    @Test void missingConfigurationFailsWithoutSending() {
        ObjectProvider<JavaMailSender> provider = mock(ObjectProvider.class);
        JavaMailSender smtp = mock(JavaMailSender.class);
        when(provider.getIfAvailable()).thenReturn(smtp);
        assertThrows(IllegalStateException.class, () -> new VerificationMailSender(provider, "", false).send("a@gmail.com", "123456"));
        verifyNoInteractions(smtp);
    }
}
