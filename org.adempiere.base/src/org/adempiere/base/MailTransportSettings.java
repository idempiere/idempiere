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

/**
 * Tenant and mail server settings for {@link IMailTransport}
 * @param AD_Client_ID tenant of the context of the email, the same one that is used to find the SMTP server in AD_SMTP.
 * It can differ from the tenant that owns the mail settings, for example when the System tenant sends the email.
 * @param host SMTP host
 * @param port SMTP port, 0 to use the default
 * @param userName user name, null if the mail server doesn't need authentication
 * @param password password or OAuth2 access token, null if the mail server doesn't need authentication
 */
public record MailTransportSettings(int AD_Client_ID, String host, int port, String userName, String password) {

	/**
	 * Without the password, to keep it out of the logs
	 */
	@Override
	public String toString() {
		return "MailTransportSettings[AD_Client_ID=" + AD_Client_ID + ", host=" + host + ", port=" + port
				+ ", userName=" + userName + "]";
	}
}
