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
package org.adempiere.base;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Predicate;

import org.compiere.util.Util;

/**
 * Shared file persistence and closest-match diagnostic utilities for
 * {@code components.blacklist} and {@code event.handlers.blacklist}.
 */
public final class BlackListUtils {

	private BlackListUtils() {
	}

	/**
	 * Validate that an entry is a non-empty single-line string safe to persist in a blacklist file.
	 *
	 * @param entry entry to validate
	 * @return trimmed entry
	 * @throws IllegalArgumentException if blank, starts with '#', or contains line-break / NUL characters
	 */
	public static String validateSingleLineEntry(String entry) {
		if (Util.isEmpty(entry, true)) {
			throw new IllegalArgumentException("Blacklist entry must not be empty");
		}
		if (entry.indexOf('\n') >= 0 || entry.indexOf('\r') >= 0 || entry.indexOf('\0') >= 0) {
			throw new IllegalArgumentException("Blacklist entry must not contain line breaks or NUL characters");
		}
		String trimmed = entry.trim();
		if (trimmed.startsWith("#")) {
			throw new IllegalArgumentException("Blacklist entry must not start with '#'");
		}
		return trimmed;
	}

	/**
	 * Read all lines from a blacklist file using UTF-8.
	 *
	 * @param file blacklist file
	 * @return mutable list of lines (empty if the file does not exist)
	 * @throws IOException if reading fails
	 */
	public static List<String> readLines(File file) throws IOException {
		if (file == null || !file.exists()) {
			return new ArrayList<>();
		}
		return new ArrayList<>(Files.readAllLines(file.toPath(), StandardCharsets.UTF_8));
	}

	/**
	 * Atomically write lines to the target blacklist file using a sibling temporary file.
	 *
	 * @param file  target file
	 * @param lines lines to write
	 * @throws IOException if writing or replacing fails
	 */
	public static void writeLinesAtomic(File file, List<String> lines) throws IOException {
		Path target = file.toPath();
		Path parent = target.getParent();
		if (parent != null && !Files.exists(parent)) {
			Files.createDirectories(parent);
		}
		Path tempDir = parent != null ? parent : Path.of(".");
		Path tempFile = Files.createTempFile(tempDir, file.getName() + ".", ".tmp");
		try {
			Files.write(tempFile, lines, StandardCharsets.UTF_8);
			try {
				Files.move(tempFile, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING);
			}
		} catch (IOException | RuntimeException e) {
			try {
				Files.deleteIfExists(tempFile);
			} catch (IOException ignored) {
				// best effort cleanup
			}
			throw e;
		}
	}

	/**
	 * Add an entry to a blacklist file while preserving existing comments, blank lines, and ordering.
	 *
	 * @param file               target file
	 * @param entry              entry line to add
	 * @param defaultHeaderLines header comments used when creating a new file
	 * @return true if the file was modified, false if the entry was already present
	 * @throws IOException if file I/O fails
	 */
	public static boolean addEntryToFile(File file, String entry, List<String> defaultHeaderLines) throws IOException {
		String normalized = validateSingleLineEntry(entry);
		List<String> lines = file.exists() ? readLines(file) : new ArrayList<>(defaultHeaderLines);
		for (String line : lines) {
			String trimmed = line.trim();
			if (!trimmed.isEmpty() && !trimmed.startsWith("#") && trimmed.equals(normalized)) {
				return false;
			}
		}
		lines.add(normalized);
		writeLinesAtomic(file, lines);
		return true;
	}

	/**
	 * Remove all active (non-comment, non-blank) lines matching {@code activeLineMatcher}
	 * while preserving comments, blank lines, and unrelated entries.
	 *
	 * @param file              target file
	 * @param activeLineMatcher predicate tested against trimmed active lines
	 * @return true if at least one line was removed
	 * @throws IOException if file I/O fails
	 */
	public static boolean removeMatchingEntriesFromFile(File file, Predicate<String> activeLineMatcher) throws IOException {
		if (!file.exists()) {
			return false;
		}
		List<String> lines = readLines(file);
		List<String> updated = new ArrayList<>(lines.size());
		boolean changed = false;
		for (String line : lines) {
			String trimmed = line.trim();
			if (!trimmed.isEmpty() && !trimmed.startsWith("#") && activeLineMatcher.test(trimmed)) {
				changed = true;
			} else {
				updated.add(line);
			}
		}
		if (changed) {
			writeLinesAtomic(file, updated);
		}
		return changed;
	}

	/**
	 * Replace all active lines matching {@code activeLineMatcher} with {@code replacements}
	 * (inserted at the position of the first match, or appended if no match existed).
	 * Comments, blank lines, and unrelated entries are preserved.
	 *
	 * @param file               target file
	 * @param activeLineMatcher  predicate tested against trimmed active lines
	 * @param replacements       replacement active lines (may be empty to remove)
	 * @param defaultHeaderLines header comments used when creating a new file
	 * @return true if the file content changed
	 * @throws IOException if file I/O fails
	 */
	public static boolean replaceMatchingEntriesInFile(File file, Predicate<String> activeLineMatcher,
			List<String> replacements, List<String> defaultHeaderLines) throws IOException {
		List<String> normalizedReplacements = new ArrayList<>();
		if (replacements != null) {
			for (String r : replacements) {
				normalizedReplacements.add(validateSingleLineEntry(r));
			}
		}
		boolean existed = file.exists();
		if (!existed && normalizedReplacements.isEmpty()) {
			return false;
		}
		List<String> lines = existed ? readLines(file) : new ArrayList<>(defaultHeaderLines);
		List<String> updated = new ArrayList<>(lines.size() + normalizedReplacements.size());
		boolean inserted = false;
		for (String line : lines) {
			String trimmed = line.trim();
			if (!trimmed.isEmpty() && !trimmed.startsWith("#") && activeLineMatcher.test(trimmed)) {
				if (!inserted) {
					updated.addAll(normalizedReplacements);
					inserted = true;
				}
			} else {
				updated.add(line);
			}
		}
		if (!inserted && !normalizedReplacements.isEmpty()) {
			updated.addAll(normalizedReplacements);
		}
		if (existed && updated.equals(lines)) {
			return false;
		}
		writeLinesAtomic(file, updated);
		return true;
	}

	/**
	 * Find the closest candidate names to {@code target} for typo diagnostics.
	 *
	 * @param target     misspelled or unknown name
	 * @param candidates known loaded names
	 * @param maxResults maximum number of suggestions
	 * @return ordered list of best suggestions (possibly empty)
	 */
	public static List<String> findClosestMatches(String target, Collection<String> candidates, int maxResults) {
		if (Util.isEmpty(target, true) || candidates == null || candidates.isEmpty() || maxResults <= 0) {
			return List.of();
		}
		String query = target.trim().toLowerCase(Locale.ROOT);
		String querySimple = simpleSegment(query);

		Set<String> uniqueCandidates = new LinkedHashSet<>(candidates);
		record Scored(String candidate, int score) {}
		List<Scored> scored = new ArrayList<>();

		for (String candidate : uniqueCandidates) {
			if (Util.isEmpty(candidate, true)) {
				continue;
			}
			String candLower = candidate.toLowerCase(Locale.ROOT);
			String candSimple = simpleSegment(candLower);

			int score = Integer.MAX_VALUE;
			if (candLower.equals(query)) {
				score = 0;
			} else if (!querySimple.isEmpty() && candSimple.equals(querySimple)) {
				score = 1;
			} else if (candLower.contains(query) || query.contains(candLower)) {
				score = 2 + Math.abs(candLower.length() - query.length());
			} else if (querySimple.length() >= 3 && (candSimple.contains(querySimple) || querySimple.contains(candSimple))) {
				score = 5 + Math.abs(candSimple.length() - querySimple.length());
			} else {
				int maxFullDist = Math.max(3, Math.min(10, query.length() / 3));
				int fullDist = levenshtein(query, candLower, maxFullDist);
				if (fullDist <= maxFullDist) {
					score = 20 + fullDist;
				} else if (querySimple.length() >= 3 && candSimple.length() >= 3) {
					int maxSimpleDist = Math.max(2, Math.min(6, querySimple.length() / 3));
					int simpleDist = levenshtein(querySimple, candSimple, maxSimpleDist);
					if (simpleDist <= maxSimpleDist) {
						score = 40 + simpleDist;
					}
				}
			}

			if (score < Integer.MAX_VALUE) {
				scored.add(new Scored(candidate, score));
			}
		}

		scored.sort(Comparator.comparingInt(Scored::score).thenComparing(Scored::candidate));
		int limit = Math.min(maxResults, scored.size());
		List<String> result = new ArrayList<>(limit);
		for (int i = 0; i < limit; i++) {
			result.add(scored.get(i).candidate());
		}
		return result;
	}

	private static String simpleSegment(String value) {
		int dot = value.lastIndexOf('.');
		int slash = value.lastIndexOf('/');
		int idx = Math.max(dot, slash);
		return idx >= 0 && idx < value.length() - 1 ? value.substring(idx + 1) : value;
	}

	private static int levenshtein(String a, String b, int maxDist) {
		int lenA = a.length();
		int lenB = b.length();
		if (Math.abs(lenA - lenB) > maxDist) {
			return maxDist + 1;
		}
		int[] prev = new int[lenB + 1];
		int[] curr = new int[lenB + 1];
		for (int j = 0; j <= lenB; j++) {
			prev[j] = j;
		}
		for (int i = 1; i <= lenA; i++) {
			curr[0] = i;
			int rowMin = curr[0];
			char ca = a.charAt(i - 1);
			for (int j = 1; j <= lenB; j++) {
				int cost = ca == b.charAt(j - 1) ? 0 : 1;
				int val = Math.min(Math.min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
				curr[j] = val;
				if (val < rowMin) {
					rowMin = val;
				}
			}
			if (rowMin > maxDist) {
				return maxDist + 1;
			}
			int[] tmp = prev;
			prev = curr;
			curr = tmp;
		}
		return prev[lenB];
	}
}
