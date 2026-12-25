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

import javax.mail.Address;
import javax.mail.MessagingException;
import javax.mail.internet.MimeMessage;

import org.compiere.util.EMail;

/**
 * Extension point for the delivery step of {@link EMail#send()}.<br/>
 * A plugin replaces the default SMTP delivery by registering an OSGi service of this type. If there is more than one,
 * the one with the highest service ranking is used. Without such a service, {@link SmtpMailTransport} is used.<br/>
 * The transport is called for every email sent through {@link EMail}, including login codes and password resets. To
 * handle only some of them (for example, by tenant or sender), delegate the others to {@link SmtpMailTransport}.
 */
public interface IMailTransport {

	/**
	 * Send a message.<br/>
	 * Returning normally means that the message was accepted, and {@link EMail#send()} reports
	 * {@link EMail#SENT_OK} to its caller. Any failure must be reported with an exception.<br/>
	 * {@link EMail} calls this method with the class loader of Java Mail as context class loader, so that the message can
	 * be written. A library that needs another context class loader must be called with that one set.
	 * @param message complete message. It can have a Bcc header, which must not be disclosed to the recipients.
	 * @param recipients addresses to deliver to. Use these and not the message headers. Can be null or empty, in which
	 * case the transport must throw an exception.
	 * @param settings tenant and mail server settings of the email
	 * @return message id assigned by the mail provider, or null to keep the id of the message. The mail log stores up to
	 * 120 characters of it.
	 * @throws MessagingException if acceptance was not confirmed. This does not prove that the message was not sent: for
	 * example, a timeout can occur after the server accepted it. Keep the original exception, or attach it as the cause,
	 * so that callers can tell the cases apart.
	 */
	public String send(MimeMessage message, Address[] recipients, MailTransportSettings settings) throws MessagingException;
}
