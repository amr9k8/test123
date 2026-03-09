package com.manageengine.idmf.fw.user;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.api.jsonapi.JSONAPIUtil;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.CommonUtil;
import com.manageengine.idmf.fw.api.json.IDMResources;
import com.manageengine.idmf.fw.error.IDMErrorCode;
import com.manageengine.idmf.fw.error.IDMException;
import com.manageengine.idmf.fw.reports.IDMReportsHandler;
import java.util.Iterator;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public abstract class IDMAbstractUserImpl implements IDMUserInterface {
   public static Logger logger = Logger.getLogger(IDMAbstractUserImpl.class.getName());

   @Override
   public JSONObject addUsers(JSONObject request) {
      JSONObject response = new JSONObject();

      try {
         JSONObject data = request.getJSONObject("data");
         JSONObject preAdd = this.preAdd(data);
         if (preAdd.has("data")) {
            data = preAdd.getJSONObject("data");
         }

         if (data.has("USER_DETAILS") && data.getJSONArray("USER_DETAILS").length() > 0) {
            DataObject usersDO = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
            JSONArray users = data.getJSONArray("USER_DETAILS");

            for (int index = 0; index < users.length(); index++) {
               JSONObject user = users.getJSONObject(index);
               long aaaUserId = createAAAUserEntry(user.getString("LOGIN_NAME"), null);
               Row userRow = new Row("IDMFUsers");
               userRow.set("USER_ID", aaaUserId);
               userRow.set("LOGIN_NAME", user.getString("LOGIN_NAME"));
               userRow.set("FIRST_NAME", user.optString("FIRST_NAME"));
               userRow.set("DISPLAY_NAME", user.optString("DISPLAY_NAME"));
               userRow.set("LAST_NAME", user.optString("LAST_NAME"));
               userRow.set("ROLE", IDMUserRole.getString(IDMUserRole.USER));
               userRow.set("STATUS", "ACTIVE");
               String addedBy = "-";
               if (this.getCurrentUser() != null) {
                  addedBy = this.getCurrentUser().getFirstName() != null ? this.getCurrentUser().getFirstName() : "-";
               }

               JSONObject modeOfAddition = data.getJSONObject("IMPORT_DETAILS") != null ? data.getJSONObject("IMPORT_DETAILS") : new JSONObject();
               userRow.set("CREATED_BY", addedBy);
               userRow.set("DIRECTORY_ID", modeOfAddition.getLong("DIRECTORY_ID"));
               userRow.set("CREATED_TIME", System.currentTimeMillis());
               usersDO.addRow(userRow);
               user.put("USER_ID", userRow.get("USER_ID"));
            }

            CommonUtil.getPersistence(new boolean[0]).add(usersDO);
            response = this.postAdd(data);
         } else if (data.has("remarks")) {
            response.put("remarks", data.get("remarks"));
         }

         if (preAdd.has("errors")) {
            response.put("errors", preAdd.get("errors"));
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, " Exception while adding users :: ", (Throwable)var14);
      }

      return response;
   }

   private static long createAAAUserEntry(String loginName, Long zuid) {
      Long aaaUserId = null;

      try {
         DataObject dObj = DBUtil.getDataObject("AAAUser", "LOGIN_NAME", loginName);
         if (dObj.isEmpty()) {
            Row aaUser = new Row("AaaUser");
            aaUser.set("ZUID", zuid);
            aaUser.set("LOGIN_NAME", loginName);
            dObj.addRow(aaUser);
            CommonUtil.getPersistence(new boolean[0]).add(dObj);
            aaaUserId = (Long)dObj.getFirstRow("AaaUser").get("USER_ID");
         } else {
            aaaUserId = (Long)dObj.getFirstRow("AaaUser").get("USER_ID");
         }
      } catch (Exception var5) {
         logger.log(Level.SEVERE, var5.getMessage(), (Throwable)var5);
      }

      return aaaUserId;
   }

   @Override
   public JSONObject updateUser(JSONObject data) {
      JSONObject response = new JSONObject();
      JSONArray errorsArray = new JSONArray();

      try {
         JSONObject attributes = data.getJSONObject("attributes");
         JSONObject preUpdate = this.preUpdate(data);
         boolean canUpdateUser = preUpdate == null || !preUpdate.has("errors") || preUpdate.getJSONArray("errors").length() <= 0;
         if (canUpdateUser) {
            JSONObject updateAttrs = IDMUserHandler.updateUser(preUpdate);
            Long userId = attributes.getLong("IDM_USER_ID");
            DataObject userDO = DBUtil.getDataObject("IDMFUsers", "USER_ID", userId);
            Row userRow = userDO.getRow("IDMFUsers");
            List columns = userRow.getColumns();
            Iterator it = updateAttrs.keys();

            while (it.hasNext()) {
               String columnName = (String)it.next();
               if (columns.contains(columnName)) {
                  userRow.set(columnName, updateAttrs.get(columnName));
               }
            }

            userDO.updateRow(userRow);
            CommonUtil.getPersistence(new boolean[0]).update(userDO);
            JSONObject user = new JSONObject();
            user.put("id", userId);
            user.put("type", IDMResources.ResourceType.USER.getResType());
            user.put("attributes", this.getUserDetails(userId));
            response.put("data", user);
            this.postUpdate(data);
         } else {
            response.put("errors", preUpdate.getJSONArray("errors"));
         }
      } catch (IDMException var15) {
         IDMException e = var15;

         try {
            errorsArray.put(e.getBaseErrorObject());
            response.put("errors", errorsArray);
         } catch (Exception var14) {
            logger.log(Level.SEVERE, var15.getMessage(), (Throwable)var14);
         }
      } catch (Exception var16) {
         logger.log(Level.SEVERE, " Exception while updating user :: ", (Throwable)var16);
      }

      return response;
   }

   @Override
   public JSONObject deleteUser(Long userID) {
      JSONObject preDelete = this.preDelete(userID);

      try {
         boolean canDeleteUser = preDelete == null || !preDelete.has("ERROR");
         if (canDeleteUser) {
            IDMUserHandler.deleteUser(userID);
            this.postDelete(preDelete);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, " Exception while deleting user :: ", (Throwable)var4);
      }

      return preDelete;
   }

   @Override
   public JSONObject getUsers(JSONObject request) {
      JSONObject resp = new JSONObject();

      try {
         resp = IDMReportsHandler.generateResource(request);
      } catch (Exception var4) {
         logger.log(Level.SEVERE, " Exception while getting users :: ", (Throwable)var4);
      }

      return resp;
   }

   @Override
   public IDMUser getUser(Long userID) {
      return IDMUser.getUser(userID);
   }

   @Override
   public JSONObject getUserDetails(Long userID) {
      JSONObject userAttrs = new JSONObject();

      try {
         Row userRow = (Row)DBUtil.getRowFromTable("IDMFUsers", "USER_ID", userID);
         if (userRow != null) {
            userAttrs = com.manageengine.ads.fw.db.util.DBUtil.getRowAsJSON(userRow);
            this.setAdditionalAttributes(userID, userAttrs);
         }
      } catch (Exception var4) {
         logger.log(Level.SEVERE, " Exception while getting user details for user :: ", (Throwable)var4);
      }

      return userAttrs;
   }

   @Override
   public void setAdditionalAttributes(Long userID, JSONObject attributes) {
   }

   @Override
   public IDMUser getCurrentUser() {
      return null;
   }

   @Override
   public IDMUser getSuperAdmin() {
      return null;
   }

   public JSONObject preAdd(JSONObject data) {
      JSONObject resp = new JSONObject();
      JSONArray errorsArr = new JSONArray();

      try {
         JSONArray userAttributes = data.getJSONArray("USER_DETAILS");
         data.remove("USER_DETAILS");
         JSONArray usersToBeAdded = new JSONArray();

         for (int i = 0; i < userAttributes.length(); i++) {
            JSONObject user = userAttributes.getJSONObject(i);
            boolean isUserExists = IDMUserHandler.isUserExists(user.getString("LOGIN_NAME"));
            if (isUserExists) {
               errorsArr.put(
                  JSONAPIUtil.getErrorObject(
                     user.getString("LOGIN_NAME"),
                     user.getString("LOGIN_NAME") + ": " + I18N.getInstance().getBundle().getString("idmf.directory.user_add.error.existing_user")
                  )
               );
            } else {
               usersToBeAdded.put(user);
            }
         }

         if (usersToBeAdded.length() > 0) {
            data.put("USER_DETAILS", usersToBeAdded);
            resp.put("data", data);
         }

         if (errorsArr.length() > 0) {
            resp = new JSONObject();
            resp.put("errors", errorsArr);
         }
      } catch (Exception var9) {
         logger.log(Level.SEVERE, var9.getMessage(), (Throwable)var9);
      }

      return resp;
   }

   public JSONObject postAdd(JSONObject data) {
      return null;
   }

   public JSONObject preUpdate(JSONObject data) throws IDMException {
      JSONObject attributes = null;

      try {
         attributes = new JSONObject(data.getJSONObject("attributes").toString());
         Long userId = attributes.getLong("IDM_USER_ID");
         IDMUser updateUser = this.getUser(userId);
         IDMUser currentUser = this.getCurrentUser();
         String updateUserRole = updateUser.getRole();
         boolean isUpdateUserOrgSuperAdmin = updateUser.getUserId().equals(this.getSuperAdmin().getUserId());
         boolean isCurrentUserSuperAdmin = IDMUserRole.getString(IDMUserRole.SUPER_ADMIN).equalsIgnoreCase(IDMUserHandler.getCurrentUserRoleString());
         boolean isActionOverSelf = updateUser.getUserId().equals(currentUser.getUserId());
         boolean isAdminUserUpdateSuperAdmin = IDMUserRole.getString(IDMUserRole.ADMINISTRATOR).equalsIgnoreCase(IDMUserHandler.getCurrentUserRoleString())
            && IDMUserRole.getString(IDMUserRole.SUPER_ADMIN).equalsIgnoreCase(updateUserRole);
         boolean isUnverifiedUser = updateUser.getRole() == null;
         if (isActionOverSelf || isUpdateUserOrgSuperAdmin || isUnverifiedUser) {
            throw new IDMException(IDMErrorCode.USER_NOT_UPDATED);
         }

         String status = attributes.optString("STATUS", null);
         if (status != null && isAdminUserUpdateSuperAdmin) {
            throw new IDMException(IDMErrorCode.USER_NOT_UPDATED);
         }

         String role = attributes.optString("ROLE", null);
         if (role != null && !isCurrentUserSuperAdmin) {
            throw new IDMException(IDMErrorCode.USER_NOT_UPDATED);
         }
      } catch (JSONException var14) {
         logger.log(Level.SEVERE, var14.getMessage(), (Throwable)var14);
      }

      return attributes;
   }

   public void postUpdate(JSONObject data) throws Exception {
   }

   public JSONObject preDelete(Long userID) {
      JSONObject response = new JSONObject();

      try {
         IDMUser currentUser = this.getCurrentUser();
         String currentUserRoleString = currentUser.getRole();
         response = this.getUserDetails(userID);
         boolean isSuperAdmin = userID.equals(this.getSuperAdmin().getUserId());
         if (userID.equals(currentUser.getUserId())) {
            response.put("ERROR", "idmf.exception.directory.users.delete.current_super_admin");
         } else if (isSuperAdmin || !currentUserRoleString.equalsIgnoreCase("Super Admin")) {
            response.put("ERROR", "idmf.exception.directory.users.delete.default_super_admin");
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, var6.getMessage(), (Throwable)var6);
      }

      return response;
   }

   public void postDelete(JSONObject userAttrs) {
   }
}
