package com.manageengine.ads.fw.common.user;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public interface UserAdapter {
   Long getUserId();

   Long getLoginId();

   boolean isCurrentUserAdmin() throws Exception;

   String getUserDisplayName(long var1) throws Exception;

   String getUserMail(long var1) throws Exception;

   JSONObject getUserMailVsUserId(Long[] var1) throws Exception;

   Locale getLocale(HttpServletRequest var1) throws Exception;

   Locale getLocale(Long var1) throws Exception;

   boolean isDefaultAdmin() throws Exception;

   boolean isDefaultAdmin(Long var1) throws Exception;

   boolean isGuest(Long var1) throws Exception;

   boolean isGuest() throws Exception;

   boolean isReadOnlyUser() throws Exception;

   boolean hasFullReadAccess() throws Exception;

   boolean isAdmin(Long var1) throws Exception;

   JSONArray getAllUserRoles() throws Exception;

   JSONArray getAllUsersInfo() throws Exception;

   HashSet<Long> getAdminUserIDs() throws Exception;

   Object getUserDetails(Long var1) throws Exception;

   HashMap<Long, String> getUserIdVsFullName() throws Exception;
}
