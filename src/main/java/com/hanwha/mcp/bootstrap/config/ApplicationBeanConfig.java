package com.hanwha.mcp.bootstrap.config;

import java.time.Clock;

import tools.jackson.databind.ObjectMapper;
import com.hanwha.mcp.application.dto.MyBatisGeneratorDefaults;
import com.hanwha.mcp.application.service.AnalyzeProjectStructureService;
import com.hanwha.mcp.application.service.DescribeServerService;
import com.hanwha.mcp.application.service.ExecuteAboxCypherService;
import com.hanwha.mcp.application.service.GenerateMyBatisMapperService;
import com.hanwha.mcp.application.service.GenerateLlmResponseService;
import com.hanwha.mcp.application.service.JsonFileService;
import com.hanwha.mcp.application.service.SearchSourceOntologyService;
import com.hanwha.mcp.application.service.SearchRagService;
import com.hanwha.mcp.application.service.SearchProductKnowledgeService;
import com.hanwha.mcp.application.usecase.AnalyzeProjectStructureUseCase;
import com.hanwha.mcp.application.usecase.DescribeServerUseCase;
import com.hanwha.mcp.application.usecase.ExecuteAboxCypherUseCase;
import com.hanwha.mcp.application.usecase.GenerateMyBatisMapperUseCase;
import com.hanwha.mcp.application.usecase.GenerateLlmResponseUseCase;
import com.hanwha.mcp.application.usecase.SearchSourceOntologyUseCase;
import com.hanwha.mcp.application.usecase.SearchRagUseCase;
import com.hanwha.mcp.application.usecase.SearchProductKnowledgeUseCase;
import com.hanwha.mcp.domain.model.ServerMetadata;
import com.hanwha.mcp.domain.model.LlmRuntimeConfiguration;
import com.hanwha.mcp.domain.repository.DatabaseSchemaInspector;
import com.hanwha.mcp.domain.repository.AboxCypherRepository;
import com.hanwha.mcp.domain.repository.JsonFileGateway;
import com.hanwha.mcp.domain.repository.LlmGateway;
import com.hanwha.mcp.domain.repository.ProjectStructureAnalyzer;
import com.hanwha.mcp.domain.repository.ServerMetadataRepository;
import com.hanwha.mcp.domain.repository.SourceOntologyRepository;
import com.hanwha.mcp.domain.repository.RagSearchGateway;
import com.hanwha.mcp.domain.repository.ProductKnowledgeRepository;
import com.hanwha.mcp.infrastructure.adapter.ConfiguredServerMetadataRepository;
import com.hanwha.mcp.infrastructure.adapter.FileSystemProjectStructureAnalyzer;
import com.hanwha.mcp.infrastructure.adapter.JdbcDatabaseSchemaInspector;
import com.hanwha.mcp.infrastructure.adapter.FileSystemJsonFileGateway;
import com.hanwha.mcp.infrastructure.adapter.ConfiguredLlmGateway;
import com.hanwha.mcp.infrastructure.adapter.Neo4jSourceOntologyRepository;
import com.hanwha.mcp.infrastructure.adapter.Neo4jAboxCypherRepository;
import com.hanwha.mcp.infrastructure.adapter.RestRagSearchGateway;
import com.hanwha.mcp.infrastructure.adapter.MarkdownProductKnowledgeRepository;
import com.hanwha.mcp.infrastructure.adapter.WikiVectorProductKnowledgeRepository;
import java.nio.file.Path;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class ApplicationBeanConfig {

	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}

	@Bean
	ServerMetadataRepository serverMetadataRepository(ServerMetadataProperties properties) {
		var metadata = new ServerMetadata(properties.name(), properties.version(), properties.description());
		return new ConfiguredServerMetadataRepository(metadata);
	}

	@Bean
	DescribeServerUseCase describeServerUseCase(ServerMetadataRepository repository, Clock clock) {
		return new DescribeServerService(repository, clock);
	}

	@Bean
	ProjectStructureAnalyzer projectStructureAnalyzer() {
		return new FileSystemProjectStructureAnalyzer();
	}

	@Bean
	AnalyzeProjectStructureUseCase analyzeProjectStructureUseCase(ProjectStructureAnalyzer analyzer) {
		return new AnalyzeProjectStructureService(analyzer);
	}

	@Bean
	JsonFileGateway jsonFileGateway(JsonFileProperties properties, ObjectMapper objectMapper) {
		return new FileSystemJsonFileGateway(
			properties.rootDirectory(), properties.maxFileSizeBytes(), objectMapper);
	}

	@Bean
	JsonFileService jsonFileService(JsonFileGateway gateway) {
		return new JsonFileService(gateway);
	}

	@Bean
	DatabaseSchemaInspector databaseSchemaInspector(MyBatisDataSourceProperties properties) {
		return new JdbcDatabaseSchemaInspector(properties);
	}

	@Bean
	MyBatisGeneratorDefaults myBatisGeneratorDefaults(MyBatisGeneratorProperties properties) {
		return new MyBatisGeneratorDefaults(properties.basePackage(), properties.defaultSchema());
	}

	@Bean
	GenerateMyBatisMapperUseCase generateMyBatisMapperUseCase(
			DatabaseSchemaInspector databaseSchemaInspector,
			MyBatisGeneratorDefaults defaults) {
		return new GenerateMyBatisMapperService(databaseSchemaInspector, defaults);
	}

	@Bean(destroyMethod = "close")
	SourceOntologyRepository sourceOntologyRepository(Neo4jOntologyProperties properties) {
		return new Neo4jSourceOntologyRepository(properties);
	}

	@Bean
	SearchSourceOntologyUseCase searchSourceOntologyUseCase(SourceOntologyRepository repository) {
		return new SearchSourceOntologyService(repository);
	}

	@Bean(destroyMethod = "close")
	AboxCypherRepository aboxCypherRepository(AboxNeo4jProperties properties) {
		return new Neo4jAboxCypherRepository(properties);
	}

	@Bean
	ExecuteAboxCypherUseCase executeAboxCypherUseCase(AboxCypherRepository repository) {
		return new ExecuteAboxCypherService(repository);
	}

	@Bean
	LlmRuntimeConfiguration llmRuntimeConfiguration(LlmRoutingProperties routing,
			OpenAiLlmProperties openAi, GeminiLlmProperties gemini) {
		return new LlmRuntimeConfiguration(routing.provider(), routing.fallbackEnabled(), routing.fallbackProvider(),
			new LlmRuntimeConfiguration.ProviderConfiguration(openAi.apiKey(), openAi.model(), openAi.baseUrl()),
			new LlmRuntimeConfiguration.ProviderConfiguration(gemini.apiKey(), gemini.model(), gemini.baseUrl()));
	}

	@Bean
	LlmGateway llmGateway(LlmRuntimeConfiguration configuration) {
		return new ConfiguredLlmGateway(configuration, RestClient.builder());
	}

	@Bean
	GenerateLlmResponseUseCase generateLlmResponseUseCase(LlmGateway gateway) {
		return new GenerateLlmResponseService(gateway);
	}

	@Bean
	RagSearchGateway ragSearchGateway(RagSearchProperties properties) {
		return new RestRagSearchGateway(properties, RestClient.builder());
	}

	@Bean
	SearchRagUseCase searchRagUseCase(RagSearchGateway gateway) {
		return new SearchRagService(gateway);
	}

	@Bean
	ProductKnowledgeRepository productKnowledgeRepository(ProductKnowledgeProperties properties) {
		var markdown = new MarkdownProductKnowledgeRepository(Path.of(properties.documentPath()));
        if (!Path.of(properties.documentPath()).getFileName().toString().equals("product-feature-and-process-guide.md"))
            return markdown;
        return new WikiVectorProductKnowledgeRepository(
            markdown,
            System.getenv().getOrDefault("WIKI_VECTOR_SEARCH_URL", "http://127.0.0.1:8000/api/wiki/search"));
	}

	@Bean
	SearchProductKnowledgeUseCase searchProductKnowledgeUseCase(ProductKnowledgeRepository repository) {
		return new SearchProductKnowledgeService(repository);
	}
}
