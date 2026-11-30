package rw.rp.huye.elibrary.repository;

import android.content.Context;
import android.content.SharedPreferences;
import android.text.TextUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import rw.rp.huye.elibrary.models.NotificationItem;

public class CustomNotificationRepository {

    private static final String PREF_NAME = "custom_notifications_pref";
    private static final String KEY_NOTIFICATIONS_JSON = "targeted_notifications_json";

    public static synchronized void sendNotification(Context context,
                                                     String title,
                                                     String message,
                                                     String type,
                                                     String targetUserId,
                                                     String targetStudentId,
                                                     String targetGroup,
                                                     String dateStr) {
        if (context == null) return;
        SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String existingJson = prefs.getString(KEY_NOTIFICATIONS_JSON, "[]");

        try {
            JSONArray array = new JSONArray(existingJson);
            JSONObject obj = new JSONObject();
            obj.put("id", "notif_" + System.currentTimeMillis());
            obj.put("title", title);
            obj.put("message", message);
            obj.put("type", type);
            obj.put("targetUserId", targetUserId == null ? "" : targetUserId);
            obj.put("targetStudentId", targetStudentId == null ? "" : targetStudentId);
            obj.put("targetGroup", targetGroup == null ? "ALL" : targetGroup);
            obj.put("date", dateStr == null ? "" : dateStr);
            array.put(obj);

            prefs.edit().putString(KEY_NOTIFICATIONS_JSON, array.toString()).apply();
        } catch (Exception ignored) {
        }
    }

    public static synchronized List<NotificationItem> getNotificationsForUser(Context context,
                                                                               String userId,
                                                                               String studentId,
                                                                               String role,
                                                                               String year) {
        List<NotificationItem> list = new ArrayList<>();
        if (context == null) return list;
        SharedPreferences prefs = context.getApplicationContext().getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE);
        String existingJson = prefs.getString(KEY_NOTIFICATIONS_JSON, "[]");

        try {
            JSONArray array = new JSONArray(existingJson);
            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);
                String targetUserId = obj.optString("targetUserId", "");
                String targetStudentId = obj.optString("targetStudentId", "");
                String targetGroup = obj.optString("targetGroup", "ALL");

                boolean isTargeted = false;
                if ("ALL".equalsIgnoreCase(targetGroup)) {
                    isTargeted = true;
                } else if ("STUDENT_SPECIFIC".equalsIgnoreCase(targetGroup)) {
                    if ((!TextUtils.isEmpty(userId) && userId.equalsIgnoreCase(targetUserId)) ||
                        (!TextUtils.isEmpty(studentId) && studentId.equalsIgnoreCase(targetStudentId))) {
                        isTargeted = true;
                    }
                } else if ("Y3".equalsIgnoreCase(targetGroup) && "Y3".equalsIgnoreCase(year)) {
                    isTargeted = true;
                } else if ("Y4".equalsIgnoreCase(targetGroup) && "Y4".equalsIgnoreCase(year)) {
                    isTargeted = true;
                } else if ("ROLE_LIBRARIAN".equalsIgnoreCase(role)) {
                    // Librarians see all sent announcements
                    isTargeted = true;
                }

                if (isTargeted) {
                    list.add(new NotificationItem(
                            obj.optString("id"),
                            obj.optString("title"),
                            obj.optString("message"),
                            obj.optString("date"),
                            obj.optString("type", "ANNOUNCEMENT"),
                            null,
                            null
                    ));
                }
            }
        } catch (Exception ignored) {
        }
        return list;
    }
}