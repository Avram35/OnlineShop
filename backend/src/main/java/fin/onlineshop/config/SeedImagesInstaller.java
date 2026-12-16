package fin.onlineshop.config;

import fin.onlineshop.catalog.service.ProductImageStorage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.InputStream;

// Samo dev profil (kao probni podaci V100/V101): slike probnih proizvoda iz resources/seed-images
// se pri pokretanju kopiraju u folder za slike, ako ih tamo jos nema. Putanje u bazu upisuje db/seed/V101.
@Profile("dev")
@Component
public class SeedImagesInstaller implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedImagesInstaller.class);

    private final ProductImageStorage storage;

    public SeedImagesInstaller(ProductImageStorage storage)
    {
        this.storage = storage;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception
    {
        int copied = 0;
        for (Resource image : new PathMatchingResourcePatternResolver().getResources("classpath:seed-images/*.webp"))
        {
            try (InputStream content = image.getInputStream())
            {
                if (storage.copyIfMissing(image.getFilename(), content))
                {
                    copied++;
                }
            }
        }
        if (copied > 0)
        {
            log.info("Probne slike proizvoda: kopirano {}", copied);
        }
    }
}
