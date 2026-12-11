package kr.co.company.habitpot;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Firebase 를 SDK 없이 REST(HttpURLConnection)로 쓴다. 모든 메소드는 네트워크를 쓰므로
 * 반드시 작업 스레드에서 불러야 한다 (11장: UI 스레드를 막으면 안 된다).
 *
 * - 인증: 익명 로그인(Identity Toolkit) → idToken 을 SharedPreferences 에 보관, 만료되면 refreshToken 으로 갱신
 * - 데이터: Cloud Firestore REST. 값은 {"stringValue": …} 같은 Firestore 형식으로 감싸고 푼다.
 *
 * 설정값(프로젝트 ID, 웹 API 키)은 local.properties → BuildConfig 로 들어온다. 비어 있으면 isConfigured() == false.
 */
final class FirebaseRest {
    private static final String PREFS = "habitpot_firebase";
    private static final int TIMEOUT_MS = 10_000;

    private final Context ctx;

    FirebaseRest(Context ctx) {
        this.ctx = ctx.getApplicationContext();
    }

    static boolean isConfigured() {
        return !BuildConfig.FIREBASE_PROJECT_ID.isEmpty() && !BuildConfig.FIREBASE_API_KEY.isEmpty();
    }

    private SharedPreferences prefs() {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    String uid() throws IOException {
        token();
        return prefs().getString("uid", "");
    }

    // ───────────── 인증 ─────────────
    private synchronized String token() throws IOException {
        SharedPreferences p = prefs();
        String id = p.getString("idToken", null);
        long exp = p.getLong("expiresAt", 0);
        if (id != null && System.currentTimeMillis() < exp - 60_000) return id;
        try {
            String refresh = p.getString("refreshToken", null);
            JSONObject res;
            if (refresh != null) {
                String body = "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(refresh, "UTF-8");
                res = new JSONObject(http("POST", "https://securetoken.googleapis.com/v1/token?key="
                        + BuildConfig.FIREBASE_API_KEY, body, "application/x-www-form-urlencoded", null));
                id = res.getString("id_token");
                p.edit().putString("idToken", id)
                        .putString("refreshToken", res.getString("refresh_token"))
                        .putString("uid", res.getString("user_id"))
                        .putLong("expiresAt", System.currentTimeMillis() + res.getLong("expires_in") * 1000)
                        .apply();
            } else {
                res = new JSONObject(http("POST", "https://identitytoolkit.googleapis.com/v1/accounts:signUp?key="
                        + BuildConfig.FIREBASE_API_KEY, "{\"returnSecureToken\":true}", "application/json", null));
                id = res.getString("idToken");
                p.edit().putString("idToken", id)
                        .putString("refreshToken", res.getString("refreshToken"))
                        .putString("uid", res.getString("localId"))
                        .putLong("expiresAt", System.currentTimeMillis() + res.getLong("expiresIn") * 1000)
                        .apply();
            }
            return id;
        } catch (JSONException e) {
            throw new IOException("로그인 응답을 읽지 못했어요", e);
        }
    }

    // ───────────── Firestore 문서 ─────────────
    private static String docsUrl() {
        return "https://firestore.googleapis.com/v1/projects/" + BuildConfig.FIREBASE_PROJECT_ID
                + "/databases/(default)/documents/";
    }

    /** 문서 읽기. 없으면 null */
    JSONObject getDoc(String path) throws IOException {
        try {
            String res = http("GET", docsUrl() + path, null, null, token());
            return res == null ? null : fromFields(new JSONObject(res).optJSONObject("fields"));
        } catch (JSONException e) {
            throw new IOException(e);
        }
    }

    /** 문서 통째로 쓰기 (없으면 만든다) */
    void setDoc(String path, JSONObject data) throws IOException {
        try {
            JSONObject body = new JSONObject().put("fields", toFields(data));
            http("PATCH", docsUrl() + path, body.toString(), "application/json", token());
        } catch (JSONException e) {
            throw new IOException(e);
        }
    }

    /** 컬렉션에 새 문서 추가 (id 자동) */
    void addDoc(String collectionPath, JSONObject data) throws IOException {
        try {
            JSONObject body = new JSONObject().put("fields", toFields(data));
            http("POST", docsUrl() + collectionPath, body.toString(), "application/json", token());
        } catch (JSONException e) {
            throw new IOException(e);
        }
    }

    /** 컬렉션 목록 (최신순 최대 limit 개). 각 항목에 "_id" 를 넣어 준다 */
    List<JSONObject> listDocs(String collectionPath, String orderByDesc, int limit) throws IOException {
        List<JSONObject> list = new ArrayList<>();
        try {
            String url = docsUrl() + collectionPath + "?pageSize=" + limit
                    + (orderByDesc == null ? "" : "&orderBy=" + URLEncoder.encode(orderByDesc + " desc", "UTF-8"));
            String res = http("GET", url, null, null, token());
            if (res == null) return list;
            JSONArray docs = new JSONObject(res).optJSONArray("documents");
            if (docs == null) return list;
            for (int i = 0; i < docs.length(); i++) {
                JSONObject d = docs.getJSONObject(i);
                JSONObject obj = fromFields(d.optJSONObject("fields"));
                String name = d.getString("name");
                obj.put("_id", name.substring(name.lastIndexOf('/') + 1));
                list.add(obj);
            }
        } catch (JSONException e) {
            throw new IOException(e);
        }
        return list;
    }

    void deleteDoc(String path) throws IOException {
        http("DELETE", docsUrl() + path, null, null, token());
    }

    // ───────────── HTTP ─────────────
    /** 응답 본문. 404 면 null, 그 밖의 오류는 IOException */
    private static String http(String method, String url, String body, String contentType, String bearer)
            throws IOException {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        try {
            con.setConnectTimeout(TIMEOUT_MS);
            con.setReadTimeout(TIMEOUT_MS);
            if ("PATCH".equals(method)) {
                // HttpURLConnection 은 PATCH 를 지원하지 않아 POST + 덮어쓰기 헤더로 보낸다
                con.setRequestMethod("POST");
                con.setRequestProperty("X-HTTP-Method-Override", "PATCH");
            } else {
                con.setRequestMethod(method);
            }
            if (bearer != null) con.setRequestProperty("Authorization", "Bearer " + bearer);
            if (body != null) {
                con.setDoOutput(true);
                con.setRequestProperty("Content-Type", contentType + "; charset=utf-8");
                try (OutputStream os = con.getOutputStream()) {
                    os.write(body.getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = con.getResponseCode();
            if (code == 404) return null;
            InputStream in = code < 400 ? con.getInputStream() : con.getErrorStream();
            String text = read(in);
            if (code >= 400) throw new IOException("서버 오류 " + code + ": " + shorten(text));
            return text;
        } finally {
            con.disconnect();
        }
    }

    private static String read(InputStream in) throws IOException {
        if (in == null) return "";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toString("UTF-8");
    }

    private static String shorten(String s) {
        return s == null ? "" : s.length() > 200 ? s.substring(0, 200) : s;
    }

    // ───────────── Firestore 값 형식 변환 ─────────────
    private static JSONObject toFields(JSONObject data) throws JSONException {
        JSONObject fields = new JSONObject();
        Iterator<String> keys = data.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            fields.put(k, toValue(data.get(k)));
        }
        return fields;
    }

    private static JSONObject toValue(Object v) throws JSONException {
        JSONObject o = new JSONObject();
        if (v == null || v == JSONObject.NULL) o.put("nullValue", JSONObject.NULL);
        else if (v instanceof Boolean) o.put("booleanValue", v);
        else if (v instanceof Integer || v instanceof Long) o.put("integerValue", String.valueOf(v));
        else if (v instanceof Number) o.put("doubleValue", ((Number) v).doubleValue());
        else if (v instanceof JSONObject) o.put("mapValue", new JSONObject().put("fields", toFields((JSONObject) v)));
        else if (v instanceof JSONArray) {
            JSONArray arr = (JSONArray) v, values = new JSONArray();
            for (int i = 0; i < arr.length(); i++) values.put(toValue(arr.get(i)));
            o.put("arrayValue", new JSONObject().put("values", values));
        } else o.put("stringValue", String.valueOf(v));
        return o;
    }

    private static JSONObject fromFields(JSONObject fields) throws JSONException {
        JSONObject out = new JSONObject();
        if (fields == null) return out;
        Iterator<String> keys = fields.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            out.put(k, fromValue(fields.getJSONObject(k)));
        }
        return out;
    }

    private static Object fromValue(JSONObject v) throws JSONException {
        if (v.has("stringValue")) return v.getString("stringValue");
        if (v.has("integerValue")) return Long.parseLong(v.getString("integerValue"));
        if (v.has("doubleValue")) return v.getDouble("doubleValue");
        if (v.has("booleanValue")) return v.getBoolean("booleanValue");
        if (v.has("mapValue")) return fromFields(v.getJSONObject("mapValue").optJSONObject("fields"));
        if (v.has("arrayValue")) {
            JSONArray values = v.getJSONObject("arrayValue").optJSONArray("values"), out = new JSONArray();
            if (values != null) for (int i = 0; i < values.length(); i++) out.put(fromValue(values.getJSONObject(i)));
            return out;
        }
        return JSONObject.NULL;
    }
}
