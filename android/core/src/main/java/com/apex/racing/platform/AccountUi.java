package com.apex.racing.platform;

/** Platform bridge for native Android account dialogs. Password fields are masked by the Android UI. */
public interface AccountUi {
    interface NameCallback { void onName(String name); }
    interface RegisterCallback { void onRegister(String email, String username, String password); }
    interface LoginCallback { void onLogin(String email, String password); }
    void promptName(String title, String currentName, NameCallback callback);
    void promptRegister(RegisterCallback callback);
    void promptLogin(LoginCallback callback);
}
