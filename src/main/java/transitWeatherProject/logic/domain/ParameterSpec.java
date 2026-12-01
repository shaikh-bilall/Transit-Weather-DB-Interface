package transitWeatherProject.logic.domain;

import com.google.common.base.Preconditions;

public record ParameterSpec(String name, String label, ParameterType type) {

    public ParameterSpec {
        checkParameterSpec(name, label, type);
    }

    private static void checkParameterSpec(String name, String label, ParameterType type) {
        Preconditions.checkNotNull(name, "ParameterSpec: name must not be null");
        Preconditions.checkNotNull(label, "ParameterSpec: label must not be null");
        Preconditions.checkNotNull(type, "ParameterSpec: type must not be null");
    }
}
