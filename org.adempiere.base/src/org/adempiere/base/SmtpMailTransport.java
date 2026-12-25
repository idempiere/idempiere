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
package org.adempiere.base;

import java.util.Objects;

import javax.mail.Address;
import javax.mail.MessagingException;
import javax.mail.Session;
import javax.mail.Transport;
import javax.mail.internet.MimeMessage;

/**
 * Default {@link IMailTransport} implementation, sends through the SMTP server of the settings.
 */
public class SmtpMailTransport implements IMailTransport {

	/**
	 * default constructor
	 */
	public SmtpMailTransport() {
	}

	@Override
	public String send(MimeMessage message, Address[] recipients, MailTransportSettings settings) throws MessagingException {
		Transport t = message.getSession().getTransport("smtp");
		try {
			if (settings.userName() != null || settings.password() != null)
				t.connect(settings.host(), settings.port(), settings.userName(), settings.password());
			else if (isServerOfSession(message.getSession(), settings))
				t.connect(); // uses the Java Mail properties, for example mail.smtp.host set for the whole server
			else
				t.connect(settings.host(), settings.port() > 0 ? settings.port() : -1, null, null);
			ClassLoader tcl = Thread.currentThread().getContextClassLoader();
			try {
				Thread.currentThread().setContextClassLoader(Session.class.getClassLoader());
				t.sendMessage(message, recipients);
			} finally {
				Thread.currentThread().setContextClassLoader(tcl);
			}
		} finally {
			try {
				t.close();
			} catch (Exception e) {
				// the result of sending is already known
			}
		}
		return null;
	}

	/**
	 * @return false if a plugin delegates with other server settings than the ones the message was created with
	 */
	private boolean isServerOfSession(Session session, MailTransportSettings settings) {
		return Objects.equals(settings.host(), session.getProperty("mail.host"))
				&& (settings.port() <= 0 || String.valueOf(settings.port()).equals(session.getProperty("mail.smtp.port")));
	}
}
