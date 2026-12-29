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
 **********************************************************************/
package org.adempiere.base.event;

/**
 * Immutable snapshot of a registered OSGi event handler topic subscription
 * and its current blacklist status.
 *
 * @param className           event handler or delegate class name
 * @param topic               subscribed OSGi event topic
 * @param filter              optional OSGi LDAP filter (empty string if none)
 * @param active              true if this topic is currently registered with OSGi EventAdmin
 * @param blacklisted         true if this handler/topic is currently suppressed by the blacklist
 * @param wildcardBlacklisted true if this handler is suppressed via a {@code [*]} wildcard rule
 * @param persisted           true if the blacklist rule suppressing this topic is persisted in {@code event.handlers.blacklist}
 */
public record EventHandlerInfo(
		String className,
		String topic,
		String filter,
		boolean active,
		boolean blacklisted,
		boolean wildcardBlacklisted,
		boolean persisted
) {
	public EventHandlerInfo {
		filter = filter == null ? "" : filter;
	}
}
