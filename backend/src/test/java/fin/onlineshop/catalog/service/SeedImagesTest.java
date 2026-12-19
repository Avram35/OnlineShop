package fin.onlineshop.catalog.service;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;

// Probne slike: svaka putanja iz V101 ima svoj fajl i obrnuto; svaki fajl je pravi WebP i nije prevelik.
class SeedImagesTest {

    @Test
    void everySeedPathHasAValidImage() throws Exception
    {
        String sql = new ClassPathResource("db/seed/V101__sample_images.sql").getContentAsString(StandardCharsets.UTF_8);
        Set<String> inSql = new TreeSet<>();
        Matcher m = Pattern.compile(Pattern.quote(ProductImageStorage.URL_PREFIX) + "([^']+)'").matcher(sql);
        while (m.find())
        {
            inSql.add(m.group(1));
        }

        Set<String> files = new TreeSet<>();
        for (Resource image : new PathMatchingResourcePatternResolver().getResources("classpath:seed-images/*"))
        {
            files.add(image.getFilename());
            byte[] bytes = image.getContentAsByteArray();
            assertThat(ProductImageStorage.detect(bytes)).as(image.getFilename()).contains("webp");
            assertThat(bytes.length).as(image.getFilename()).isLessThan(200 * 1024);
        }

        assertThat(inSql).hasSize(19);
        assertThat(files).isEqualTo(inSql);
        assertThat(files).allMatch(name -> name.matches("^00000000-0000-0000-0000-[0-9]{12}\\.webp$"));
    }
}
