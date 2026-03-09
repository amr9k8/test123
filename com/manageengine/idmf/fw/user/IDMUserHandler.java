package com.manageengine.idmf.fw.user;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.ads.fw.common.util.JSONUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import com.manageengine.idmf.fw.error.IDMException;
import com.manageengine.idmf.fw.reports.IDMReportsHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IDMUserHandler {
   private static Logger logger = Logger.getLogger(IDMUserHandler.class.getName());
   private static IDMUserInterface userImpl = IDMAPIFactory.getUserImpl();

   public static JSONObject getIDMUser(Long userId) {
      Criteria userCriteria = new Criteria(Column.getColumn("AaaUser", "USER_ID"), userId, 0);
      return getIDMUser(userCriteria);
   }

   public static JSONObject getIDMUser(String userName) {
      return getIDMUser(userName, null);
   }

   public static JSONObject getIDMUser(String userName, Long appConfigId) {
      Criteria userCriteria = new Criteria(Column.getColumn("AaaUser", "USER_NAME"), userName, 0, false);
      if (appConfigId != null) {
         userCriteria = userCriteria.and(new Criteria(Column.getColumn("AaaUser", "PRIMARY_APP_CONFIG_ID"), appConfigId, 0));
      }

      return getIDMUser(userCriteria);
   }

   private static JSONObject getIDMUser(Criteria userCriteria) {
      try {
         DataObject idmUserDO = CommonUtil.getPersistence(new boolean[0]).get("AaaUser", userCriteria);
         if (idmUserDO.containsTable("AaaUser")) {
            return DBUtil.getRowAsJSON(idmUserDO.getFirstRow("AaaUser"));
         }
      } catch (Exception var2) {
         logger.log(Level.SEVERE, "Error occurred while getting IDM user details :: " + var2.getMessage(), (Throwable)var2);
      }

      return null;
   }

   public static boolean isUserExists(String loginName) {
      return isUserExists(loginName, null);
   }

   public static boolean isUserExists(String loginName, Long directoryId) {
      try {
         Criteria userCri = new Criteria(Column.getColumn("IDMFUsers", "LOGIN_NAME"), loginName, 0, false);
         if (directoryId != null) {
            userCri = userCri.and(new Criteria(Column.getColumn("IDMFUsers", "DIRECTORY_ID"), directoryId, 0));
         }

         DataObject idmUser = CommonUtil.getPersistence(new boolean[0]).get("IDMFUsers", userCri);
         if (!idmUser.isEmpty()) {
            return true;
         }
      } catch (DataAccessException var4) {
         logger.log(Level.SEVERE, var4.getMessage(), (Throwable)var4);
      }

      return false;
   }

   public static JSONObject updateUser(JSONObject attributes) {
      try {
         Long userId = attributes.getLong("IDM_USER_ID");
         String status = attributes.optString("STATUS", null);
         String role = attributes.optString("ROLE", null);
         IDMUser updateUser = userImpl.getUser(userId);
         if (status != null) {
            status = !status.equalsIgnoreCase("ACTIVE") ? "INACTIVE" : "ACTIVE";
            attributes.put("STATUS", status);
         }

         if (role != null && getCurrentUserRole() == IDMUserRole.SUPER_ADMIN) {
            IDMUserRole userRole = IDMUserRole.valueOf(role);

            try {
               setUserRole(userRole, userImpl.getUser(userId));
               attributes.put("ROLE", IDMUserRole.getString(userRole));
            } catch (Exception var7) {
               logger.log(Level.SEVERE, var7.getMessage(), (Throwable)var7);
            }
         }

         attributes.put("FIRST_NAME", attributes.optString("FIRST_NAME", updateUser.getFirstName()));
         attributes.put("LAST_NAME", attributes.optString("LAST_NAME", updateUser.getLastName()));
         attributes.put("DISPLAY_NAME", attributes.optString("DISPLAY_NAME", updateUser.getDisplayName()));
      } catch (JSONException var8) {
         logger.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
      }

      return attributes;
   }

   public static JSONObject deleteUser(Persistence persistence, Long directoryID, String loginName) {
      JSONObject deletedUserDetails = new JSONObject();

      try {
         Criteria idmUserCri = new Criteria(Column.getColumn("IDMFUsers", "LOGIN_NAME"), loginName, 0, false);
         idmUserCri = idmUserCri.and(new Criteria(Column.getColumn("IDMFUsers", "DIRECTORY_ID"), directoryID, 0));
         DataObject idmUserDO = persistence.get("IDMFUsers", idmUserCri);
         if (idmUserDO.containsTable("IDMFUsers")) {
            Row idmUserRow = idmUserDO.getFirstRow("IDMFUsers");
            JSONObject data = new JSONObject();
            data.put("id", idmUserRow.get("USER_ID"));
            deletedUserDetails = IDMManageUserHandler.deleteUser(data);
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, var8.getMessage(), (Throwable)var8);
      }

      return deletedUserDetails;
   }

   public static void deleteUser(Long userId) {
      try {
         Criteria deleteUserCriteria = new Criteria(Column.getColumn("IDMFUsers", "USER_ID"), userId, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(deleteUserCriteria);
      } catch (DataAccessException var2) {
         logger.log(Level.SEVERE, var2.getMessage(), (Throwable)var2);
      }
   }

   public static void deleteUser(String emailId) {
      try {
         Criteria deleteUserCriteria = new Criteria(Column.getColumn("IDMFUsers", "LOGIN_NAME"), emailId, 0);
         CommonUtil.getPersistence(new boolean[0]).delete(deleteUserCriteria);
      } catch (DataAccessException var2) {
         logger.log(Level.SEVERE, var2.getMessage(), (Throwable)var2);
      }
   }

   public static String getCurrentUserRoleString() throws IDMException {
      try {
         IDMUserRole userRole = getCurrentUserRole();
         return userRole != null ? IDMUserRole.getString(userRole) : null;
      } catch (Exception var2) {
         logger.log(Level.SEVERE, var2.getMessage(), (Throwable)var2);
         return null;
      }
   }

   public static IDMUserRole getCurrentUserRole() {
      IDMUser currentUser = userImpl.getCurrentUser();
      return currentUser != null ? IDMUserRole.getRole(currentUser.getRole()) : null;
   }

   public static IDMUserRole getUserRole(Long userId) {
      IDMUserRole result = null;
      JSONObject userObject = userImpl.getUserDetails(userId);

      try {
         if (userObject != null && userObject.length() > 0) {
            String role = userObject.getString("ROLE");
            result = IDMUserRole.getRole(role);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, var4.getMessage());
      }

      return result;
   }

   public static void setCurrentUserRole(IDMUserRole userRole) {
      IDMUser user = userImpl.getCurrentUser();
      setUserRole(userRole, user);
   }

   public static void setUserRole(IDMUserRole userRole, IDMUser user) {
      long userId = user.getUserId();

      try {
         DataObject dataObject = com.manageengine.ads.fw.common.db.DBUtil.getDataObject("IDMFUsers", "USER_ID", userId);
         Row idmUserRow = dataObject.getRow("IDMFUsers");
         idmUserRow.set("ROLE", IDMUserRole.getString(userRole));
         dataObject.updateRow(idmUserRow);
         CommonUtil.getPersistence(new boolean[0]).update(dataObject);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }
   }

   public static JSONObject getAssignedUnassignedEntityDetails(JSONObject requestData, Criteria defaultCriteria) {
      JSONObject resp = new JSONObject();

      try {
         JSONArray searchCritArray = requestData.has("SEARCH_CRITERIA") ? new JSONArray(requestData.getString("SEARCH_CRITERIA")) : null;
         String resourceName = requestData.optString("RESOURCE_NAME");
         Row dataModelRow = (Row)com.manageengine.ads.fw.common.db.DBUtil.getRowFromTable("IDMFResources", "RESOURCE_NAME", resourceName);
         Long resourceId = (Long)dataModelRow.get("RESOURCE_ID");
         JSONObject requestParams = new JSONObject();
         requestParams.put("PAGE_NUMBER", requestData.optInt("PAGE_NUMBER", 1));
         requestParams.put("PAGE_SIZE", requestData.optInt("PAGE_SIZE", 25));
         requestParams.put("search", searchCritArray);
         requestParams.put("RESOURCE_NAME", resourceName);
         requestParams.put("RESOURCE_ID", resourceId);
         DataObject columnsDO = IDMReportsHandler.getResourceColumnDO(resourceId);
         SelectQuery reportQuery = IDMReportsHandler.generateResourceQuery(columnsDO, requestParams, resourceId);
         Criteria reportCriteria = reportQuery.getCriteria();
         reportQuery.setCriteria(reportCriteria == null ? defaultCriteria : reportCriteria.and(defaultCriteria));
         resp = IDMReportsHandler.generateResourceData(reportQuery, columnsDO, requestParams);
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Error while generating assigned user data : " + var11.getMessage(), (Throwable)var11);
      }

      return resp;
   }

   public static Row addUserObject(JSONObject userObject) throws Exception {
      if (userObject.optString("LOGIN_NAME", null) == null) {
         throw new Exception("LOGIN_NAME should not be a NULL value");
      } else {
         Row idmfUserRow = null;

         try {
            idmfUserRow = JSONUtil.convertJSONToRow("IDMFUsers", userObject);
            DataObject userDO = new WritableDataObject();
            userDO.addRow(idmfUserRow);
            CommonUtil.getPersistence(new boolean[0]).add(userDO);
         } catch (Exception var3) {
            logger.log(Level.SEVERE, "Error while adding idmf user entry :: " + var3.getMessage(), (Throwable)var3);
         }

         return idmfUserRow;
      }
   }

   public static void updateUserObject(JSONObject userObject, Row updateRow) {
      try {
         JSONUtil.convertJSONToRow(userObject, updateRow);
         DataObject dObj = CommonUtil.getPersistence(new boolean[0])
            .get("IDMFUsers", new Criteria(Column.getColumn("IDMFUsers", "USER_ID"), updateRow.get("USER_ID"), 0));
         dObj.updateRow(updateRow);
         CommonUtil.getPersistence(new boolean[0]).update(dObj);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Error while adding idmf user entry :: ", (Throwable)var3);
      }
   }

   public static void updateLicensedUserDetails(JSONObject userObject) {
      com.manageengine.ads.fw.common.db.DBUtil.updateRow(
         "IDMFUsers", new Criteria(Column.getColumn("IDMFUsers", "USER_ID"), userObject.getLong("USER_ID"), 0), userObject
      );
   }

   public static void updateUserLastActivity(Long userID) {
      try {
         DataObject userObj = com.manageengine.ads.fw.common.db.DBUtil.getDataObject("IDMFUsers", "USER_ID", userID);
         Row idmfUserRow = userObj.getFirstRow("IDMFUsers");
         idmfUserRow.set("LAST_ACTIVITY", System.currentTimeMillis());
         userObj.updateRow(idmfUserRow);
         CommonUtil.getPersistence(new boolean[0]).update(userObj);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Error while updating last activity of the user : " + var3.getMessage(), (Throwable)var3);
      }
   }
}
