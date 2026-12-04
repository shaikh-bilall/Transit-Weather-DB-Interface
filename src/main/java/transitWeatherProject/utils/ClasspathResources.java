package transitWeatherProject.utils;

import com.google.common.base.Preconditions;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Reads the text files packaged with the application.
 */
public final class ClasspathResources {

    // Prevents instantiation.
    private ClasspathResources() {
    }

    /**
     * Reads a packaged text file.
     *
     * @param resource the file's path among the packaged files
     * @return the file's text
     */
    public static String readUtf8(
        final String resource
    )
        throws IOException
    {
        Preconditions.checkNotNull(
            resource,
            "ClasspathResources.readUtf8: resource must not be null"
        );

        final String text;
        try (InputStream in = ClasspathResources.class.getResourceAsStream(resource)) {
            Preconditions.checkArgument(
                in != null,
                "ClasspathResources.readUtf8: resource must exist"
            );
            text = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        return text;
    }
}
