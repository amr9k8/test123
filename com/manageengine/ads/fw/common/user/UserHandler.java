package com.manageengine.ads.fw.common.user;

import com.manageengine.ads.fw.common.util.ObjectFactory;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class UserHandler {
   private static final Logger LOGGER = Logger.getLogger(UserHandler.class.getName());
   private static final UserAdapter USER_ADAPTER;
   public static final String USER_ID = "USER_ID";

   public static UserAdapter getUserAdapter() {
      return USER_ADAPTER;
   }

   public static Long getUserId() {
      return USER_ADAPTER.getUserId();
   }

   public static Long getLoginId() {
      return USER_ADAPTER.getLoginId();
   }

   public static String getUserDisplayName(long userId) throws Exception {
      return USER_ADAPTER.getUserDisplayName(userId);
   }

   public static String getUserDisplayName() throws Exception {
      return getUserDisplayName(getUserId());
   }

   public static String getUserMail(Long userId) throws Exception {
      return USER_ADAPTER.getUserMail(userId);
   }

   public static JSONObject getUserMailVsUserId(Long[] userIds) throws Exception {
      return USER_ADAPTER.getUserMailVsUserId(userIds);
   }

   public static Locale getLocale(HttpServletRequest request) throws Exception {
      return USER_ADAPTER.getLocale(request);
   }

   public static boolean isDefaultAdmin() throws Exception {
      return USER_ADAPTER.isDefaultAdmin();
   }

   public static boolean isDefaultAdmin(Long userId) throws Exception {
      return USER_ADAPTER.isDefaultAdmin(userId);
   }

   public static boolean isGuest(Long userId) throws Exception {
      return USER_ADAPTER.isGuest(userId);
   }

   public static boolean isReadOnlyUser() throws Exception {
      return USER_ADAPTER.isReadOnlyUser();
   }

   public static boolean hasFullReadAccess() throws Exception {
      return USER_ADAPTER.hasFullReadAccess();
   }

   public static boolean isAdmin(Long userId) throws Exception {
      return USER_ADAPTER.isAdmin(userId);
   }

   public static final boolean isAdmin() throws Exception {
      return USER_ADAPTER.isAdmin(getUserId());
   }

   public static JSONArray getAllUserRoles() throws Exception {
      return USER_ADAPTER.getAllUserRoles();
   }

   public static JSONArray getAllUsersInfo() throws Exception {
      return USER_ADAPTER.getAllUsersInfo();
   }

   public static HashSet<Long> getAdminUserIDs() throws Exception {
      return USER_ADAPTER.getAdminUserIDs();
   }

   public static Object getUserDetails(Long userId) throws Exception {
      return USER_ADAPTER.getUserDetails(userId);
   }

   public static HashMap<Long, String> getUserIdVsFullName() throws Exception {
      return USER_ADAPTER.getUserIdVsFullName();
   }

   static {
      UserAdapter userAdapter = null;

      try {
         userAdapter = (UserAdapter)ObjectFactory.getInstance().getImpl("USER_IMPL_CLASS");
      } catch (Exception var5) {
         LOGGER.log(Level.SEVERE, "Exception occurred while loading static block of UserHandler", (Throwable)var5);
      } finally {
         USER_ADAPTER = userAdapter;
      }
   }
}
