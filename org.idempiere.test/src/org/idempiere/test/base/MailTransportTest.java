/***********************************************************************
 * This file is part of iDempiere ERP Open Source                      *
 * http://www.idempiere.org                                            *
 *                                                                     *
 * Copyright (C) Contributors                                          *
 *                                                                     *
 * This program is free software; you can redistribute it and/or       *
 * modify it under the terms of the GNU General Public License         *
 * as published by the Free Software Foundation; either version 2      *
 * of the License, or (at your option) any later version.              *
 *                                                                     *
 * This program is distributed in the hope that it will be useful,     *
 * but WITHOUT ANY WARRANTY; without even the implied warranty of      *
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the        *
 * GNU General Public License for more details.                        *
 *                                                                     *
 * You should have received a copy of the GNU General Public License   *
 * along with this program; if not, write to the Free Software         *
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston,          *
 * MA 02110-1301, USA.                                                 *
 *                                                                     *
 * Contributors:                                                       *
 * - Norbert Bede                                                      *
 **********************************************************************/
package org.idempiere.test.base;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import javax.mail.Address;
import javax.mail.MessagingException;
import javax.mail.Session;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;

import org.adempiere.base.Core;
import org.adempiere.base.IMailTransport;
import org.adempiere.base.MailTransportSettings;
import org.adempiere.base.SmtpMailTransport;
import org.compiere.model.MSysConfig;
import org.compiere.util.EMail;
import org.compiere.util.Env;
import org.idempiere.test.AbstractTestCase;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.osgi.framework.Constants;
import org.osgi.framework.FrameworkUtil;
import org.osgi.framework.ServiceRegistration;

/**
 * Tests for {@link IMailTransport} and its use by {@link EMail}
 */
public class MailTransportTest extends AbstractTestCase {

	private static final String FROM = "sender@mailtransport.test";
	private static final String TO = "to@mailtransport.test";
	private static final String CC = "cc@mailtransport.test";
	private static final String BCC = "bcc@mailtransport.test";

	/** Records what it gets, and sends nothing */
	private static class RecordingTransport implements IMailTransport {
		private List<String> recipients;
		private MailTransportSettings settings;
		private String messageID;
		private MessagingException failure;

		@Override
		public String send(MimeMessage message, Address[] recipients, MailTransportSettings settings) throws MessagingException {
			this.recipients = Arrays.stream(recipients).map(Address::toString).toList();
			this.settings = settings;
			if (failure != null)
				throw failure;
			return messageID;
		}
	}

	private EMail createEMail(String host, int port) {
		return new EMail(Env.getCtx(), host, port, false, FROM, TO, "Subject", "Message", false);
	}

	private MockedStatic<Core> mockTransport(IMailTransport transport) {
		MockedStatic<Core> mocked = Mockito.mockStatic(Core.class, Mockito.CALLS_REAL_METHODS);
		mocked.when(Core::getMailTransport).thenReturn(transport);
		return mocked;
	}

	@Test
	public void testCustomTransport() {
		RecordingTransport transport = new RecordingTransport();
		transport.messageID = "<provider-id@mailtransport.test>";
		EMail email = createEMail("smtp.mailtransport.test", 2525);
		email.addCc(CC);
		email.addBcc(BCC);
		try (MockedStatic<Core> mocked = mockTransport(transport)) {
			assertEquals(EMail.SENT_OK, email.send());
		}
		assertTrue(email.isSentOK());
		assertTrue(transport.recipients.containsAll(List.of(TO, CC, BCC)), "Recipients: " + transport.recipients);
		assertEquals(getAD_Client_ID(), transport.settings.AD_Client_ID());
		assertEquals("smtp.mailtransport.test", transport.settings.host());
		assertEquals(2525, transport.settings.port());
		assertEquals(transport.messageID, email.getMessageID(), "Message id of the provider not used");
	}

	@Test
	public void testCustomTransportFailure() {
		RecordingTransport transport = new RecordingTransport();
		transport.failure = new MessagingException("Refused by provider");
		try (MockedStatic<Core> mocked = mockTransport(transport)) {
			EMail email = createEMail("localhost", 0);
			String result = email.send();
			assertTrue(result.contains("Refused by provider"), result);
			assertFalse(email.isSentOK());

			EMail emailEx = createEMail("localhost", 0);
			assertSame(transport.failure, assertThrows(MessagingException.class, emailEx::sendEx));
			assertFalse(emailEx.isSentOK());
		}
	}

	@Test
	public void testCustomTransportCanWriteMessage() throws Exception {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		IMailTransport transport = (message, recipients, settings) -> {
			try {
				message.writeTo(out);
			} catch (IOException e) {
				throw new MessagingException("Could not write the message", e);
			}
			return null;
		};
		EMail email = createEMail("localhost", 0);
		email.addAttachment("content".getBytes(StandardCharsets.UTF_8), "text/plain", "attachment.txt");
		try (MockedStatic<Core> mocked = mockTransport(transport)) {
			assertEquals(EMail.SENT_OK, email.sendEx());
		}
		assertTrue(out.toString(StandardCharsets.UTF_8).contains("attachment.txt"), "Attachment not written");
	}

	@Test
	public void testDontSendToAddress() {
		String redirectTo = "redirect@mailtransport.test";
		RecordingTransport transport = new RecordingTransport();
		try (MockedStatic<Core> mocked = mockTransport(transport);
			 MockedStatic<MSysConfig> config = Mockito.mockStatic(MSysConfig.class, Mockito.CALLS_REAL_METHODS)) {
			config.when(() -> MSysConfig.getBooleanValue(MSysConfig.MAIL_DONT_SEND_TO_ADDRESS, false, getAD_Client_ID()))
				.thenReturn(true);
			config.when(() -> MSysConfig.getValue(MSysConfig.MAIL_SEND_BCC_TO_ADDRESS, getAD_Client_ID()))
				.thenReturn(redirectTo);
			EMail email = createEMail("localhost", 0);
			email.addCc(CC);
			assertEquals(EMail.SENT_OK, email.send());
		}
		assertEquals(List.of(redirectTo), transport.recipients);
	}

	@Test
	public void testTransportSelection() {
		// delegates to the default, so that emails of tests running in parallel are not affected
		class PluginTransport extends SmtpMailTransport {
		}
		PluginTransport low = new PluginTransport();
		PluginTransport high = new PluginTransport();
		assertEquals(SmtpMailTransport.class, Core.getMailTransport().getClass(), "SMTP is not the default");
		ServiceRegistration<IMailTransport> lowRegistration = register(low, 1);
		try {
			assertSame(low, Core.getMailTransport());
			ServiceRegistration<IMailTransport> highRegistration = register(high, 2);
			try {
				assertSame(high, Core.getMailTransport(), "Service ranking not used");
			} finally {
				highRegistration.unregister();
			}
			assertSame(low, Core.getMailTransport());
		} finally {
			lowRegistration.unregister();
		}
		assertEquals(SmtpMailTransport.class, Core.getMailTransport().getClass(), "No return to SMTP");
	}

	private ServiceRegistration<IMailTransport> register(IMailTransport transport, int ranking) {
		Hashtable<String, Object> properties = new Hashtable<>();
		properties.put(Constants.SERVICE_RANKING, ranking);
		return FrameworkUtil.getBundle(getClass()).getBundleContext().registerService(IMailTransport.class, transport, properties);
	}

	@Test
	public void testDefaultSmtpTransport() throws Exception {
		try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
			 MockedStatic<Core> mocked = mockTransport(new SmtpMailTransport())) {
			CompletableFuture<List<String>> session = CompletableFuture.supplyAsync(() -> receive(server));
			EMail email = createEMail(server.getInetAddress().getHostAddress(), server.getLocalPort());
			email.addBcc(BCC);
			assertEquals(EMail.SENT_OK, email.send());
			List<String> lines = session.get(10, TimeUnit.SECONDS);
			assertTrue(lines.contains("RCPT TO:<" + TO + ">"), lines.toString());
			assertTrue(lines.contains("RCPT TO:<" + BCC + ">"), lines.toString());
			assertTrue(lines.contains("Message-ID: " + email.getMessageID()), lines.toString());
			assertFalse(lines.stream().anyMatch(l -> l.startsWith("Bcc:")), "Bcc disclosed: " + lines);
		}
	}

	@Test
	public void testDelegateToOtherSmtpServer() throws Exception {
		try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
			 ServerSocket unused = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
			server.setSoTimeout(10000);
			String host = server.getInetAddress().getHostAddress();
			int unusedPort = unused.getLocalPort();
			unused.close();
			IMailTransport transport = (message, recipients, settings) -> new SmtpMailTransport().send(message, recipients,
					new MailTransportSettings(settings.AD_Client_ID(), host, server.getLocalPort(), null, null));
			CompletableFuture<List<String>> session = CompletableFuture.supplyAsync(() -> receive(server));
			EMail email = createEMail(host, unusedPort);
			try (MockedStatic<Core> mocked = mockTransport(transport)) {
				assertEquals(EMail.SENT_OK, email.send());
			}
			List<String> lines = session.get(10, TimeUnit.SECONDS);
			assertTrue(lines.contains("RCPT TO:<" + TO + ">"), lines.toString());
		}
	}

	@Test
	public void testServerWideSmtpHost() throws Exception {
		try (ServerSocket server = new ServerSocket(0, 1, InetAddress.getLoopbackAddress())) {
			server.setSoTimeout(10000);
			CompletableFuture<List<String>> session = CompletableFuture.supplyAsync(() -> receive(server));
			// same properties as EMail creates when Java is started with -Dmail.smtp.host
			Properties props = new Properties();
			props.put("mail.smtp.host", server.getInetAddress().getHostAddress());
			props.put("mail.host", "smtp.mailtransport.test");
			props.put("mail.smtp.port", String.valueOf(server.getLocalPort()));
			MimeMessage message = new MimeMessage(Session.getInstance(props));
			message.setFrom(FROM);
			message.setText("test");
			new SmtpMailTransport().send(message, new Address[] {new InternetAddress(TO)},
					new MailTransportSettings(0, "smtp.mailtransport.test", server.getLocalPort(), null, null));
			List<String> lines = session.get(10, TimeUnit.SECONDS);
			assertTrue(lines.contains("RCPT TO:<" + TO + ">"), lines.toString());
		}
	}

	/** Minimal SMTP server for one message */
	private static List<String> receive(ServerSocket server) {
		List<String> lines = new ArrayList<>();
		try (Socket socket = server.accept();
			 BufferedReader in = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
			 PrintWriter out = new PrintWriter(socket.getOutputStream(), false, StandardCharsets.UTF_8)) {
			reply(out, "220 test");
			boolean data = false;
			String line;
			while ((line = in.readLine()) != null) {
				lines.add(line);
				if (data) {
					if (".".equals(line)) {
						data = false;
						reply(out, "250 accepted");
					}
				} else if ("DATA".equals(line)) {
					data = true;
					reply(out, "354 go ahead");
				} else if ("QUIT".equals(line)) {
					reply(out, "221 bye");
					break;
				} else {
					reply(out, "250 OK");
				}
			}
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
		return lines;
	}

	private static void reply(PrintWriter out, String line) {
		out.print(line + "\r\n");
		out.flush();
	}
}
