package com.hanwha.mcp.infrastructure.adapter;

import com.hanwha.mcp.domain.model.ProductKnowledgeExcerpt;
import com.hanwha.mcp.domain.repository.ProductKnowledgeRepository;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class MarkdownProductKnowledgeRepository implements ProductKnowledgeRepository {
    private static final long MAX_DOCUMENT_BYTES = 256 * 1024;
    private final Path document;
    private volatile Snapshot snapshot;

    public MarkdownProductKnowledgeRepository(Path document) {
        if (document == null || !document.getFileName().toString().endsWith(".md"))
            throw new IllegalArgumentException("product knowledge document must be a Markdown file");
        this.document = document.toAbsolutePath().normalize();
    }

    @Override
    public List<ProductKnowledgeExcerpt> search(String question, int limit) {
        if (question == null || question.isBlank() || limit <= 0) return List.of();
        Set<String> query = terms(question);
        return current().sections().stream().map(section -> new Scored(section, score(query, section)))
            .filter(value -> value.score() >= 3)
            .sorted(Comparator.comparingInt(Scored::score).reversed())
            .limit(Math.min(limit, 5))
            .map(value -> value.section().excerpt()).toList();
    }

    private synchronized Snapshot current() {
        try {
            if (!Files.isRegularFile(document) || Files.size(document) > MAX_DOCUMENT_BYTES)
                throw new IllegalStateException("제품 지식 문서를 사용할 수 없습니다.");
            FileTime modified = Files.getLastModifiedTime(document);
            long size = Files.size(document);
            if (snapshot == null || !snapshot.modified().equals(modified) || snapshot.size() != size) {
                String markdown = Files.readString(document, StandardCharsets.UTF_8);
                snapshot = new Snapshot(modified, size, index(markdown, sourceName()));
            }
            return snapshot;
        } catch (IOException exception) {
            if (snapshot != null) return snapshot;
            throw new IllegalStateException("제품 지식 문서를 읽을 수 없습니다.");
        }
    }

    private String sourceName() {
        String name = document.getFileName().toString();
        return name.equals("product-feature-and-process-guide.md") ? "docs/product-specs/" + name : name;
    }

    private static List<Section> index(String markdown, String source) {
        List<Section> sections = new ArrayList<>();
        String parent = "", heading = "";
        StringBuilder content = new StringBuilder();
        for (String line : markdown.split("\\R")) {
            if (line.startsWith("## ") || line.startsWith("### ")) {
                add(sections, heading, content.toString(), source);
                content.setLength(0);
                if (line.startsWith("## ")) { parent = line.substring(3).trim(); heading = parent; }
                else heading = parent + " / " + line.substring(4).trim();
            } else if (!heading.isBlank() && line.startsWith("| ") && !line.startsWith("| ---")) {
                String[] cells = line.split("\\|", -1);
                if (cells.length >= 4 && !Set.of("화면", "기본 역할", "구분").contains(cells[1].trim())) {
                    add(sections, heading, content.toString(), source);
                    content.setLength(0);
                    add(sections, heading + " / " + cells[1].trim(), cells[2].trim()
                        + (cells.length > 4 ? " · " + cells[3].trim() : ""), source);
                }
            } else if (!line.isBlank()) content.append(line).append('\n');
        }
        add(sections, heading, content.toString(), source);
        return List.copyOf(sections);
    }

    private static void add(List<Section> sections, String heading, String body, String source) {
        String content = body.trim();
        if (heading.isBlank() || content.isBlank() || heading.startsWith("6. ") || heading.equals("근거 문서")
            || heading.equals("5. 현재 구현과 후속 제안의 경계")) return;
        String status = content.contains("후속 제안") || content.contains("후속 범위") ? "후속 제안" : "현재 구현";
        ProductKnowledgeExcerpt excerpt = new ProductKnowledgeExcerpt(heading, status,
            content.substring(0, Math.min(content.length(), 1100)), source);
        sections.add(new Section(excerpt, terms(heading), terms(content)));
    }

    private static int score(Set<String> query, Section section) {
        int value = 0;
        for (String term : query) {
            if (section.headingTerms().contains(term)) value += 5;
            if (section.contentTerms().contains(term)) value++;
        }
        return value;
    }

    private static Set<String> terms(String text) {
        Set<String> result = new HashSet<>();
        String normalized = Normalizer.normalize(text, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        for (String word : normalized.split("[^\\p{L}\\p{N}]+")) {
            if (word.length() < 2) continue;
            result.add(word);
            if (word.length() >= 3) for (int i = 0; i < word.length() - 1; i++)
                result.add(word.substring(i, i + 2));
        }
        return result;
    }

    private record Section(ProductKnowledgeExcerpt excerpt, Set<String> headingTerms, Set<String> contentTerms) { }
    private record Scored(Section section, int score) { }
    private record Snapshot(FileTime modified, long size, List<Section> sections) { }
}
