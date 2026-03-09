package com.manageengine.idmf.fw.user;

import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import java.io.Serializable;
import java.util.logging.Level;
import java.util.logging.Logger;

public class IDMUser implements Serializable {
   private static Logger logger = Logger.getLogger(IDMUser.class.getName());
   private Long userId = null;
   private Long directoryId = null;
   private String firstName = null;
   private String lastName = null;
   private String displayName = null;
   private String loginName = null;
   private String role = null;
   private String status = null;
   private Long createdTime = null;
   private String createdBy = null;
   private Long lastLoginTime = null;

   public Long getUserId() {
      return this.userId;
   }

   public void setUserId(Long userId) {
      this.userId = userId;
   }

   public Long getDirectoryId() {
      return this.directoryId;
   }

   public void setDirectoryId(Long directoryId) {
      this.directoryId = directoryId;
   }

   public String getFirstName() {
      return this.firstName;
   }

   public void setFirstName(String firstName) {
      this.firstName = firstName;
   }

   public String getLastName() {
      return this.lastName;
   }

   public void setLastName(String lastName) {
      this.lastName = lastName;
   }

   public String getDisplayName() {
      return this.displayName;
   }

   public void setDisplayName(String displayName) {
      this.displayName = displayName;
   }

   public String getFullName() {
      return this.firstName + this.lastName;
   }

   public String getLoginName() {
      return this.loginName;
   }

   public void setLoginName(String loginName) {
      this.loginName = loginName;
   }

   public String getRole() {
      return this.role;
   }

   public void setRole(String role) {
      this.role = role;
   }

   public String getStatus() {
      return this.status;
   }

   public void setStatus(String status) {
      this.status = status;
   }

   public Long getCreatedTime() {
      return this.createdTime;
   }

   public void setCreatedTime(Long createdTime) {
      this.createdTime = createdTime;
   }

   public String getCreatedBy() {
      return this.createdBy;
   }

   public void setCreatedBy(String createdBy) {
      this.createdBy = createdBy;
   }

   public Long getLastLoginTime() {
      return this.lastLoginTime;
   }

   public void setLastLoginTime(Long lastLoginTime) {
      this.lastLoginTime = lastLoginTime;
   }

   public static IDMUser getUser(Long userID) {
      if (userID != null) {
         try {
            Row userRow = (Row)DBUtil.getRowFromTable("IDMFUsers", "USER_ID", userID);
            if (userRow != null) {
               IDMUser user = new IDMUser();
               user.setUserId((Long)userRow.get("USER_ID"));
               user.setDirectoryId((Long)userRow.get("DIRECTORY_ID"));
               user.setFirstName((String)userRow.get("FIRST_NAME"));
               user.setLastName((String)userRow.get("LAST_NAME"));
               user.setDisplayName((String)userRow.get("DISPLAY_NAME"));
               user.setLoginName((String)userRow.get("LOGIN_NAME"));
               user.setRole((String)userRow.get("ROLE"));
               user.setStatus((String)userRow.get("STATUS"));
               user.setCreatedTime((Long)userRow.get("CREATED_TIME"));
               user.setCreatedBy((String)userRow.get("CREATED_BY"));
               user.setLastLoginTime((Long)userRow.get("LAST_ACTIVITY"));
               return user;
            }
         } catch (Exception var3) {
            logger.log(Level.SEVERE, "Exception while getting user details for user :: ", (Throwable)var3);
         }
      }

      return null;
   }
}
