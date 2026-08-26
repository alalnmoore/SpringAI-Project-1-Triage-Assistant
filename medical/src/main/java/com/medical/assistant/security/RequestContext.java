package com.medical.assistant.security;

public final class RequestContext {

    private static final ThreadLocal<Context> HOLDER = new ThreadLocal<>();

    private RequestContext() {
    }

    public static void set(String userId, String username) {
        HOLDER.set(new Context(userId, username));
    }

    public static String getUserId() {
        Context context = HOLDER.get();
        return context == null ? null : context.userId();
    }

    public static String getUsername() {
        Context context = HOLDER.get();
        return context == null ? null : context.username();
    }

    public static void clear() {
        HOLDER.remove();
    }

    private record Context(String userId, String username) {
    }
}
