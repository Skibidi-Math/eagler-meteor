package incari.tools.survey;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * The compile's class path, minus the class files of client classes an {@code absent} rule leaves
 * off ({@link Origins#isLeftOut}). TeaVM then finds them missing, as it finds a deleted library's,
 * and each reference to one is a finding (the survey) or a removed reference (the web build).
 *
 * <p>Only the class files the jars hold are hidden: the survey's own stand-ins for missing classes,
 * under {@code stubRoot}, stay visible, so its analysis carries on past them as past any missing
 * class.
 */
public final class LeftOutHidingLoader extends URLClassLoader {

    private final Origins origins;
    private final @Nullable String stubRoot;

    /** @param stubRoot the directory of the survey's stubs, or {@code null} (the web build has none) */
    public LeftOutHidingLoader(URL[] urls, ClassLoader parent, Origins origins, @Nullable URL stubRoot) {
        super(urls, parent);
        this.origins = origins;
        this.stubRoot = stubRoot == null ? null : stubRoot.toExternalForm();
    }

    @Override
    public @Nullable URL getResource(String name) {
        if (!leftOut(name)) {
            return super.getResource(name);
        }
        Enumeration<URL> found;
        try {
            found = super.getResources(name);
        } catch (IOException e) {
            return null;
        }
        while (found.hasMoreElements()) {
            URL url = found.nextElement();
            if (isStub(url)) {
                return url;
            }
        }
        return null;
    }

    @Override
    public Enumeration<URL> getResources(String name) throws IOException {
        if (!leftOut(name)) {
            return super.getResources(name);
        }
        List<URL> stubs = new ArrayList<>();
        Enumeration<URL> found = super.getResources(name);
        while (found.hasMoreElements()) {
            URL url = found.nextElement();
            if (isStub(url)) {
                stubs.add(url);
            }
        }
        return Collections.enumeration(stubs);
    }

    private boolean isStub(URL url) {
        return stubRoot != null && url.toExternalForm().startsWith(stubRoot);
    }

    private boolean leftOut(String name) {
        return name.endsWith(".class")
                && origins.isLeftOut(name.substring(0, name.length() - 6).replace('/', '.'));
    }
}
