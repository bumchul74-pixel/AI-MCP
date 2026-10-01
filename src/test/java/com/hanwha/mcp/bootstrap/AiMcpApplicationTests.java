package com.hanwha.mcp.bootstrap;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import com.hanwha.mcp.bootstrap.mcp.JsonFileMcpAdapter;

@SpringBootTest
class AiMcpApplicationTests {

	@Autowired
	JsonFileMcpAdapter jsonFileMcpAdapter;
	
	@Test
	void contextLoads() {
		org.assertj.core.api.Assertions.assertThat(this.jsonFileMcpAdapter).isNotNull();
	}

}
