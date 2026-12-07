package com.apex.racing.network;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.utils.Json;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** HTTPS client for the Vercel API. DATABASE_URL and all Neon credentials stay server-side. */
public final class ApiClient {
    public interface Callback { void onComplete(Result result); }
    public static final class Result {
        public final boolean ok;
        public final int status;
        public final String body;
        public final String error;
        public Result(boolean ok, int status, String body, String error) {
            this.ok=ok; this.status=status; this.body=body; this.error=error;
        }
        public JsonValue json() { try { return new JsonReader().parse(body == null || body.isEmpty() ? "{}" : body); } catch (Exception e) { return new JsonValue(JsonValue.ValueType.object); } }
    }

    private final String baseUrl;
    private final Preferences preferences;
    private final ExecutorService executor = Executors.newFixedThreadPool(2);
    private final Json json = new Json();
    private volatile String authToken;

    public ApiClient(String baseUrl) {
        this.baseUrl = baseUrl == null ? "" : baseUrl.trim().replaceAll("/+$", "");
        this.preferences = Gdx.app.getPreferences("apex-racing-auth");
        this.authToken = preferences.getString("sessionToken", "");
    }

    public boolean isConfigured() {
        return baseUrl.startsWith("https://") && !baseUrl.contains("YOUR-VERCEL") && !baseUrl.contains("example.com");
    }
    public boolean isSignedIn() { return authToken != null && !authToken.isEmpty(); }
    public void signOut() { authToken=""; preferences.remove("sessionToken"); preferences.flush(); }

    public void register(String email, String username, String password, Callback callback) {
        Map<String,Object> body = new HashMap<>(); body.put("email",email); body.put("username",username); body.put("password",password);
        request("POST","/auth/register",json.toJson(body),false,true,callback);
    }
    public void createGuest(String username, Callback callback) {
        Map<String,Object> body = new HashMap<>(); body.put("username",username);
        request("POST","/auth/guest",json.toJson(body),false,true,callback);
    }
    public void login(String email, String password, Callback callback) {
        Map<String,Object> body = new HashMap<>(); body.put("email",email); body.put("password",password);
        request("POST","/auth/login",json.toJson(body),false,true,callback);
    }
    public void fetchProfile(Callback callback) { request("GET","/profile",null,true,false,callback); }
    public void updateUsername(String username, Callback callback) {
        Map<String,Object> body=new HashMap<>(); body.put("username",username);
        request("PATCH","/profile",json.toJson(body),true,false,callback);
    }
    public void fetchCars(Callback callback) { request("GET","/cars",null,true,false,callback); }
    public void unlockCar(String carId, Callback callback) {
        Map<String,Object> body=new HashMap<>(); body.put("carId",carId);
        request("POST","/cars/unlock",json.toJson(body),true,false,callback);
    }
    public void fetchLeaderboard(String trackId, Callback callback) {
        request("GET","/leaderboard?trackId="+trackId+"&limit=20",null,false,false,callback);
    }
    public void submitLap(String trackId, String carId, long lapTimeMs, long driftScore, Callback callback) {
        Map<String,Object> body=new HashMap<>();
        body.put("trackId",trackId); body.put("carId",carId); body.put("lapTimeMs",lapTimeMs);
        body.put("driftScore",driftScore); body.put("physicsVersion","apex-java-0.2.0");
        request("POST","/laps",json.toJson(body),true,false,callback);
    }
    public void fetchTutorialProgress(Callback callback) {
        request("GET","/tutorial/progress",null,true,false,callback);
    }
    public void saveTutorialProgress(String lessonId, int stars, Callback callback) {
        Map<String,Object> body=new HashMap<>(); body.put("lessonId",lessonId); body.put("stars",stars);
        request("POST","/tutorial/progress",json.toJson(body),true,false,callback);
    }
    public void saveTokenFromResponse(Result result) {
        if (result == null || !result.ok) return;
        JsonValue root=result.json();
        String token=root.getString("token", "");
        if (!token.isEmpty()) { authToken=token; preferences.putString("sessionToken",token); preferences.flush(); }
    }

    private void request(String method, String path, String body, boolean requireAuth, boolean captureToken, Callback callback) {
        if (!isConfigured()) {
            deliver(callback,new Result(false,0,"","Ustaw api_base_url w androidApp/src/main/assets/api.properties."));
            return;
        }
        if (requireAuth && !isSignedIn()) {
            deliver(callback,new Result(false,401,"","Zaloguj się, aby użyć funkcji online."));
            return;
        }
        executor.submit(() -> {
            HttpURLConnection connection=null;
            Result result;
            try {
                connection=(HttpURLConnection)new URL(baseUrl+path).openConnection();
                connection.setRequestMethod(method);
                connection.setConnectTimeout(8000);
                connection.setReadTimeout(10000);
                connection.setRequestProperty("Accept","application/json");
                connection.setRequestProperty("User-Agent","ApexRacing-Android/0.2");
                if (body != null) {
                    connection.setDoOutput(true);
                    connection.setRequestProperty("Content-Type","application/json; charset=utf-8");
                    byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
                    try (OutputStream out=connection.getOutputStream()) { out.write(bytes); }
                }
                if (isSignedIn()) connection.setRequestProperty("Authorization","Bearer "+authToken);
                int status=connection.getResponseCode();
                InputStream stream=status>=200 && status<400 ? connection.getInputStream() : connection.getErrorStream();
                StringBuilder response=new StringBuilder();
                if (stream != null) try (BufferedReader reader=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))) {
                    String line; while ((line=reader.readLine())!=null) response.append(line);
                }
                result=new Result(status>=200 && status<300,status,response.toString(),null);
            } catch (Exception e) {
                result=new Result(false,-1,"",e.getClass().getSimpleName()+": "+e.getMessage());
            } finally { if (connection!=null) connection.disconnect(); }
            Result finalResult=result;
            if (captureToken && finalResult.ok) saveTokenFromResponse(finalResult);
            deliver(callback,finalResult);
        });
    }
    private void deliver(Callback callback, Result result) {
        if (callback != null) Gdx.app.postRunnable(() -> callback.onComplete(result));
    }
    public void close() { executor.shutdownNow(); }
}
