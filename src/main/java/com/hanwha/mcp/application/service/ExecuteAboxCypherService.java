package com.hanwha.mcp.application.service;

import java.util.regex.Pattern;

import com.hanwha.mcp.application.dto.AboxCypherQuery;
import com.hanwha.mcp.application.usecase.ExecuteAboxCypherUseCase;
import com.hanwha.mcp.domain.model.AboxCypherExecution;
import com.hanwha.mcp.domain.repository.AboxCypherRepository;

public class ExecuteAboxCypherService implements ExecuteAboxCypherUseCase {

	private static final int MAX_CYPHER_LENGTH = 20_000;
	private static final int MAX_RECORDS = 1_000;
	private static final Pattern MUTATING_CLAUSE = Pattern.compile(
		"(?<![A-Z0-9_])(CREATE|MERGE|INSERT|DELETE|DETACH|SET|REMOVE|DROP|ALTER|RENAME|GRANT|DENY|REVOKE|FOREACH|CALL|USE|START|STOP|TERMINATE)(?![A-Z0-9_])|(?<![A-Z0-9_])LOAD\\s+CSV(?![A-Z0-9_])",
		Pattern.CASE_INSENSITIVE);

	private final AboxCypherRepository repository;

	public ExecuteAboxCypherService(AboxCypherRepository repository) {
		this.repository = repository;
	}

	@Override
	public AboxCypherExecution execute(AboxCypherQuery query) {
		validate(query);
		return this.repository.executeRead(query.cypher(), query.parameters(), query.maxRecords());
	}

	private static void validate(AboxCypherQuery query) {
		if (query.cypher().isBlank()) {
			throw new IllegalArgumentException("cypher must not be blank");
		}
		if (query.cypher().length() > MAX_CYPHER_LENGTH) {
			throw new IllegalArgumentException("cypher must be at most " + MAX_CYPHER_LENGTH + " characters");
		}
		if (query.maxRecords() > MAX_RECORDS) {
			throw new IllegalArgumentException("maxRecords must be at most " + MAX_RECORDS);
		}

		var executableText = stripLiteralsAndComments(query.cypher()).trim();
		if (MUTATING_CLAUSE.matcher(executableText).find()) {
			throw new IllegalArgumentException("Only read-only Cypher is allowed; mutating clauses and CALL are blocked");
		}
		var semicolon = executableText.indexOf(';');
		if (semicolon >= 0 && !executableText.substring(semicolon + 1).isBlank()) {
			throw new IllegalArgumentException("Only one Cypher statement is allowed");
		}
	}

	static String stripLiteralsAndComments(String cypher) {
		var result = new StringBuilder(cypher.length());
		var state = State.NORMAL;
		for (int index = 0; index < cypher.length(); index++) {
			char current = cypher.charAt(index);
			char next = index + 1 < cypher.length() ? cypher.charAt(index + 1) : '\0';

			switch (state) {
				case NORMAL -> {
					if (current == '\'' || current == '"' || current == '`') {
						state = current == '\'' ? State.SINGLE_QUOTE
							: current == '"' ? State.DOUBLE_QUOTE : State.BACKTICK;
						result.append(' ');
					}
					else if (current == '/' && next == '/') {
						state = State.LINE_COMMENT;
						result.append("  ");
						index++;
					}
					else if (current == '/' && next == '*') {
						state = State.BLOCK_COMMENT;
						result.append("  ");
						index++;
					}
					else {
						result.append(current);
					}
				}
				case SINGLE_QUOTE, DOUBLE_QUOTE, BACKTICK -> {
					char terminator = state == State.SINGLE_QUOTE ? '\'' : state == State.DOUBLE_QUOTE ? '"' : '`';
					result.append(' ');
					if (current == '\\' && next != '\0') {
						result.append(' ');
						index++;
					}
					else if (current == terminator) {
						state = State.NORMAL;
					}
				}
				case LINE_COMMENT -> {
					result.append(current == '\n' ? '\n' : ' ');
					if (current == '\n') {
						state = State.NORMAL;
					}
				}
				case BLOCK_COMMENT -> {
					result.append(' ');
					if (current == '*' && next == '/') {
						result.append(' ');
						index++;
						state = State.NORMAL;
					}
				}
			}
		}
		return result.toString();
	}

	private enum State {
		NORMAL, SINGLE_QUOTE, DOUBLE_QUOTE, BACKTICK, LINE_COMMENT, BLOCK_COMMENT
	}
}
