package cz.cvut.simecmat.painting.pagination;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;

class PageResponseTest {
    @ParameterizedTest
    @MethodSource("pages")
    void mapsPageResponse(int page, int size, List<String> content) {
        var source = new PageImpl<>(content, PageRequest.of(page, size), 5);

        PageResponse<String> response = PageResponse.from(source);

        assertThat(response.content()).isEqualTo(content);
        assertThat(response.page()).isEqualTo(page);
        assertThat(response.size()).isEqualTo(size);
        assertThat(response.totalElements()).isEqualTo(5);
    }

    private static Stream<Arguments> pages() {
        return Stream.of(
                arguments(1, 2, List.of("c", "d")),
                arguments(999, 20, List.of())
        );
    }
}
