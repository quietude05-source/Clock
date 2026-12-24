package com.adku.clock;

/* Calls newer Android methods by name, since the build uses an older SDK jar. */
final class Sys {
    static Object call(Object o, String name, Class<?>[] types, Object... args) {
        try {
            Class<?> k = o instanceof android.content.Context ? android.content.Context.class : o.getClass();
            return k.getMethod(name, types).invoke(o, args);
        }
        catch (Exception e) { return null; }
    }
}
