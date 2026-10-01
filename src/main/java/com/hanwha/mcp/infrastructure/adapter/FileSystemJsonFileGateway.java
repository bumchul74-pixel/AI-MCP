package com.hanwha.mcp.infrastructure.adapter;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import com.hanwha.mcp.domain.model.JsonFileDocument;
import com.hanwha.mcp.domain.model.JsonFileWriteResult;
import com.hanwha.mcp.domain.repository.JsonFileGateway;

public class FileSystemJsonFileGateway implements JsonFileGateway {

	private final Path rootDirectory;
	private final long maxFileSizeBytes;
	private final ObjectMapper objectMapper;

	public FileSystemJsonFileGateway(String rootDirectory, long maxFileSizeBytes, ObjectMapper objectMapper) {
		if (rootDirectory == null || rootDirectory.isBlank()) {
			throw new IllegalArgumentException("JSON file root directory must be configured");
		}
		if (maxFileSizeBytes < 1) {
			throw new IllegalArgumentException("JSON maximum file size must be greater than zero");
		}
		this.objectMapper = objectMapper;
		this.maxFileSizeBytes = maxFileSizeBytes;
		this.rootDirectory = initializeRoot(rootDirectory);
	}

	@Override
	public JsonFileWriteResult write(String relativePath, String json, boolean overwrite, boolean prettyPrint) {
		Path target = resolve(relativePath);
		ensureNoSymbolicLinks(target);
		boolean existed = Files.exists(target, LinkOption.NOFOLLOW_LINKS);
		if (existed && !overwrite) {
			throw new IllegalArgumentException("JSON file already exists; set overwrite to true to replace it");
		}
		byte[] content = serialize(json, prettyPrint);
		ensureWithinSizeLimit(content.length);
		writeAtomically(target, content, overwrite);
		return new JsonFileWriteResult(relativePath, content.length, existed);
	}

	@Override
	public JsonFileDocument read(String relativePath) {
		Path target = resolve(relativePath);
		ensureNoSymbolicLinks(target);
		if (!Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS) || !Files.isReadable(target)) {
			throw new IllegalArgumentException("JSON file does not exist or is not readable");
		}
		try {
			ensureWithinSizeLimit(Files.size(target));
			byte[] content = Files.readAllBytes(target);
			ensureWithinSizeLimit(content.length);
			String json = this.objectMapper.readTree(content).toString();
			return new JsonFileDocument(relativePath, json, content.length);
		}
		catch (JacksonException exception) {
			throw new IllegalArgumentException("File does not contain valid JSON", exception);
		}
		catch (IOException exception) {
			throw new IllegalStateException("JSON file could not be read", exception);
		}
	}

	private Path initializeRoot(String configuredRoot) {
		try {
			Path root = Path.of(configuredRoot).toAbsolutePath().normalize();
			Files.createDirectories(root);
			return root.toRealPath();
		}
		catch (IOException | RuntimeException exception) {
			throw new IllegalStateException("JSON file root directory could not be initialized", exception);
		}
	}

	private Path resolve(String relativePath) {
		Path suppliedPath;
		try {
			suppliedPath = Path.of(relativePath);
		}
		catch (RuntimeException exception) {
			throw new IllegalArgumentException("relativePath is not a valid file path", exception);
		}
		if (suppliedPath.isAbsolute()) {
			throw new IllegalArgumentException("relativePath must be relative to the configured JSON root");
		}
		Path resolved = this.rootDirectory.resolve(suppliedPath).normalize();
		if (resolved.equals(this.rootDirectory) || !resolved.startsWith(this.rootDirectory)) {
			throw new IllegalArgumentException("relativePath must stay within the configured JSON root");
		}
		return resolved;
	}

	private void ensureNoSymbolicLinks(Path target) {
		Path current = this.rootDirectory;
		for (Path segment : this.rootDirectory.relativize(target)) {
			current = current.resolve(segment);
			if (Files.exists(current, LinkOption.NOFOLLOW_LINKS) && Files.isSymbolicLink(current)) {
				throw new IllegalArgumentException("Symbolic links are not allowed in JSON file paths");
			}
		}
	}

	private byte[] serialize(String json, boolean prettyPrint) {
		try {
			var node = this.objectMapper.readTree(json);
			return prettyPrint
				? this.objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(node)
				: this.objectMapper.writeValueAsBytes(node);
		}
		catch (JacksonException exception) {
			throw new IllegalArgumentException("jsonData must be valid JSON", exception);
		}
	}

	private void writeAtomically(Path target, byte[] content, boolean overwrite) {
		Path temporaryFile = null;
		try {
			Files.createDirectories(target.getParent());
			ensureNoSymbolicLinks(target);
			temporaryFile = Files.createTempFile(target.getParent(), ".json-write-", ".tmp");
			Files.write(temporaryFile, content);
			moveIntoPlace(temporaryFile, target, overwrite);
		}
		catch (java.nio.file.FileAlreadyExistsException exception) {
			throw new IllegalArgumentException("JSON file already exists; set overwrite to true to replace it", exception);
		}
		catch (IOException exception) {
			throw new IllegalStateException("JSON file could not be written", exception);
		}
		finally {
			deleteTemporaryFile(temporaryFile);
		}
	}

	private void moveIntoPlace(Path source, Path target, boolean overwrite) throws IOException {
		if (!overwrite) {
			Files.move(source, target);
			return;
		}
		try {
			Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
		}
		catch (AtomicMoveNotSupportedException exception) {
			Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
		}
	}

	private void deleteTemporaryFile(Path temporaryFile) {
		if (temporaryFile == null) {
			return;
		}
		try {
			Files.deleteIfExists(temporaryFile);
		}
		catch (IOException ignored) {
			// The primary operation result is more useful than a temporary-file cleanup failure.
		}
	}

	private void ensureWithinSizeLimit(long sizeBytes) {
		if (sizeBytes > this.maxFileSizeBytes) {
			throw new IllegalArgumentException("JSON data exceeds the configured maximum file size");
		}
	}
}
