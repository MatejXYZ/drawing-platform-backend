package cz.cvut.simecmat.painting.pagination;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.data.autoconfigure.web.DataWebAutoConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.data.domain.Pageable;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(PaginationMvcTest.TestController.class)
@ContextConfiguration(classes = PaginationMvcTest.TestController.class)
@ImportAutoConfiguration(DataWebAutoConfiguration.class)
@AutoConfigureMockMvc(addFilters = false)
class PaginationMvcTest {
    @Autowired
    private MockMvc mvc;

    @ParameterizedTest
    @CsvSource({
            "/test-pagination, 0, 20",
            "/test-pagination?page=2&size=7, 2, 7",
            "/test-pagination?size=101, 0, 100"
    })
    void resolvesPaginationParameters(String path, int page, int size) throws Exception {
        mvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(page))
                .andExpect(jsonPath("$.size").value(size));
    }

    @RestController
    static class TestController {
        @GetMapping("/test-pagination")
        Map<String, Integer> pagination(Pageable pageable) {
            return Map.of("page", pageable.getPageNumber(), "size", pageable.getPageSize());
        }
    }
}
