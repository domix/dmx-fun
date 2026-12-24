package dmx.fun.architecture;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.Location;
import dmx.fun.Resource;
import dmx.fun.Tuple2;
import java.lang.module.ModuleDescriptor;
import java.net.URI;
import java.net.URL;
import java.util.Map;
import java.util.stream.Collectors;

/** The compiled classes of every published dmx-fun module. */
final class ProductionClasses {

    /** The dmx-fun modules on the class path, by the location of their classes. */
    private static final Map<Location, ModuleDescriptor> MODULES = findModules();

    // Imported by location: importing by package would miss a class in the wrong package.
    static final JavaClasses PRODUCTION_CLASSES = new ClassFileImporter().importLocations(MODULES.keySet());

    private ProductionClasses() {}

    private static Map<Location, ModuleDescriptor> findModules() {
        return ProductionClasses.class.getClassLoader().resources("module-info.class")
            .map(file -> new Tuple2<>(locationOf(file), readDescriptor(file)))
            .filter(module -> (module._2().name() + ".").startsWith("dmx.fun."))
            .collect(Collectors.toUnmodifiableMap(Tuple2::_1, Tuple2::_2));
    }

    private static Location locationOf(URL moduleInfo) {
        return Location.of(URI.create(moduleInfo.toString().replaceFirst("module-info\\.class$", "")));
    }

    private static ModuleDescriptor readDescriptor(URL moduleInfo) {
        return Resource.fromAutoCloseable(moduleInfo::openStream)
            .use(ModuleDescriptor::read)
            .getOrThrow(IllegalStateException::new);
    }

    static ModuleDescriptor moduleOf(JavaClass type) {
        var source = type.getSource().orElseThrow().getUri().toString();
        return MODULES.entrySet().stream()
            .filter(module -> source.startsWith(module.getKey().asURI().toString()))
            .findFirst()
            .orElseThrow()
            .getValue();
    }
}
