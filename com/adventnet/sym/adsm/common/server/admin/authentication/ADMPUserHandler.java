package com.adventnet.sym.adsm.common.server.admin.authentication;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.internal.UniqueValueHolder;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.ADSSPException;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.manageengine.adssp.server.license.LicenseUtil;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

public class ADMPUserHandler {
   private static Logger logger = Logger.getLogger(ADMPUserHandler.class.getName());

   public static Long addDomainUser(String loginName, String domainName) throws Exception {
      try {
         LicenseUtil.isUserCountExceeded();
      } catch (Exception var6) {
         throw new ADSSPException("adssp.exception.java.license.license_exceeded_contact_admin");
      }

      Long loginId = null;

      try {
         String[] props = new String[]{"sAMAccountName", "name", "displayName", "mail", "givenName", "initials", "sn"};
         Properties properties = UserUtil.getUserObjectDetails(loginName, domainName, props);
         return addDomainUser(properties, domainName);
      } catch (Exception var5) {
         var5.printStackTrace();
         throw new ADSSPException(var5.getMessage());
      }
   }

   public static Long addDomainUser(Properties properties, String domainName) throws Exception {
      Long loginId = null;

      try {
         if (properties != null && !properties.isEmpty()) {
            Long mLiteRoleId = AuthUtil.getRoleId("DomainUser");
            loginId = addADUser(properties, domainName, false, mLiteRoleId);
            setRoleForUser(loginId, new Long(10000L), "false");
            LicenseUtil.consumeDefaultUserLicenseIfNot(loginId);
            addUserPersonalRow(loginId);
            return loginId;
         } else {
            throw new ADSSPException("adssp.exception.java.userh_user_not_found");
         }
      } catch (Exception var4) {
         var4.printStackTrace();
         throw new ADSSPException(var4.getMessage());
      }
   }

   public static boolean updateUser(Long loginID, Long roleID, String Credential) {
      boolean status = false;

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADMPUsersRoleMapping", "LOGIN_ID"), loginID, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADMPUsersRoleMapping", criteria);
         Row row = dataObject.getRow("ADMPUsersRoleMapping");
         row.set("ADMP_ROLE_ID", roleID);
         row.set("USER_CREDENTIAL", Credential);
         dataObject.updateRow(row);
         CommonUtil.getPersistence().update(dataObject);
         CommonUtil.getPersistence().delete(new Criteria(Column.getColumn("ADMPUsersOUMapping", "LOGIN_ID"), loginID, 0));
         status = true;
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Error in updating user Account");
         var7.printStackTrace();
      }

      return status;
   }

   public static void updateUserName(Long loginId, String name) {
      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("AaaLogin", crit);
         Row row = dataObject.getRow("AaaLogin");
         row.set("NAME", name);
         dataObject.updateRow(row);
         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var5) {
         var5.printStackTrace();
      }
   }

   public static Hashtable getUser(Long loginId) {
      Hashtable hash = new Hashtable();

      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get("AaaLogin", crit);
         Row userRow = obj.getFirstRow("AaaLogin");
         hash.put("NAME", userRow.get("NAME"));
         hash.put("DOMAIN_NAME", userRow.get("DOMAINNAME"));
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      System.out.println(" GET USER : " + hash);
      return hash;
   }

   private static Long addADUser(String userDN, String domainName, boolean adminUser, Long roleId) throws Exception {
      Properties properties = getUserDetails(userDN, domainName);
      return addADUser(properties, domainName, adminUser, roleId);
   }

   public static Long addUserDetailsInAAATable(Properties prop, String domainName, Long roleId, String loginName) {
      logger.log(Level.FINE, "addUserDetailsInAAATable Starting....");
      UniqueValueHolder loginId = null;
      Properties properties = prop;

      try {
         WritableDataObject dobj = new WritableDataObject();
         Row userRow = new Row("AaaUser");
         userRow.set("FULL_NAME", properties.getProperty("name"));
         userRow.set("DISPLAY_NAME", properties.getProperty("displayName"));
         userRow.set("EMAIL_ADDRESS", properties.getProperty("mail"));
         userRow.set("FIRST_NAME", properties.getProperty("givenName"));
         userRow.set("MIDDLE_NAME", properties.getProperty("initials"));
         userRow.set("LAST_NAME", properties.getProperty("sn"));
         dobj.addRow(userRow);
         Row loginRow = new Row("AaaLogin");
         loginRow.set("NAME", loginName);
         loginRow.set("USER_ID", userRow.get("USER_ID"));
         loginRow.set("DOMAINNAME", domainName);
         dobj.addRow(loginRow);
         loginId = (UniqueValueHolder)loginRow.get("LOGIN_ID");
         Row accRow = new Row("AaaAccount");
         accRow.set("SERVICE_ID", AuthUtil.getServiceId("System"));
         accRow.set("ACCOUNTPROFILE_ID", AuthUtil.getAccountProfileId("Profile 2"));
         accRow.set("LOGIN_ID", loginRow.get("LOGIN_ID"));
         Row passwordRow = new Row("AaaPassword");
         if (properties.getProperty("PASSWORD") != null) {
            passwordRow.set("PASSWORD", properties.getProperty("PASSWORD"));
         } else {
            passwordRow.set("PASSWORD", loginName);
         }

         passwordRow.set("PASSWDPROFILE_ID", AuthUtil.getPasswordProfileId("Profile 1"));
         dobj.addRow(passwordRow);
         Row accPassRow = new Row("AaaAccPassword");
         accPassRow.set("ACCOUNT_ID", accRow.get("ACCOUNT_ID"));
         accPassRow.set("PASSWORD_ID", passwordRow.get("PASSWORD_ID"));
         dobj.addRow(accPassRow);
         Row accAuthRow = new Row("AaaAuthorizedRole");
         accAuthRow.set("ACCOUNT_ID", accRow.get("ACCOUNT_ID"));
         accAuthRow.set("ROLE_ID", roleId);
         dobj.addRow(accAuthRow);
         dobj.addRow(accRow);
         int noOfSubAccounts = -1;
         Row accOwnerProfileRow = new Row("AaaAccOwnerProfile");
         accOwnerProfileRow.set("ACCOUNT_ID", accRow.get("ACCOUNT_ID"));
         accOwnerProfileRow.set("ALLOWED_SUBACCOUNT", new Integer(noOfSubAccounts));
         dobj.addRow(accOwnerProfileRow);
         if (properties.get("ADMP_ROLE_ID") != null) {
            Row admpuserrolemapping = new Row("ADMPUsersRoleMapping");
            admpuserrolemapping.set("LOGIN_ID", loginId);
            admpuserrolemapping.set("ADMP_ROLE_ID", properties.get("ADMP_ROLE_ID"));
            dobj.addRow(admpuserrolemapping);
         }

         AuthUtil.createUserAccount(dobj);
         logger.log(Level.INFO, "Successfully Created Account for HelpDesk user : " + loginName + " of " + domainName + " domain");
      } catch (Exception var16) {
         logger.log(Level.INFO, "Errror : " + var16);
         logger.log(Level.INFO, "Problem in creating account : " + loginName + " of " + domainName + " domain ");
      }

      logger.log(Level.INFO, "   addUserDetailsInAAATable Ending....");
      return (Long)loginId.getValue();
   }

   private static Long addADUser(Properties properties, String domainName, boolean adminUser, Long roleId) throws Exception {
      Long loginId = null;
      if (properties != null) {
         String loginName = properties.getProperty("sAMAccountName");
         loginId = addUserDetailsInAAATable(properties, domainName, roleId, loginName);
      }

      return loginId;
   }

   private static Properties getUserDetails(String userDN, String domainName) throws Exception {
      new Properties();
      ArrayList attributeList = new ArrayList();

      for (String string : ADMPAuthUtil.ADMP_USER_LDAP_ATTRIBUTES) {
         attributeList.add(string);
      }

      Properties properties = ADHandler.getObjectProperties(domainName, 1L, userDN, attributeList);

      for (String string : ADMPAuthUtil.ADMP_USER_LDAP_ATTRIBUTES) {
         if (properties.get(string) != null) {
            ArrayList list = (ArrayList)properties.get(string);
            properties.setProperty(string, list.get(0).toString());
         } else {
            properties.setProperty(string, "-");
         }
      }

      return properties;
   }

   private static boolean setRoleForUser(Long loginId, Long roleID, String Credential) {
      try {
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         Row row = new Row("ADMPUsersRoleMapping");
         row.set("LOGIN_ID", loginId);
         row.set("ADMP_ROLE_ID", roleID);
         row.set("USER_CREDENTIAL", Credential);
         dataObject.addRow(row);
         CommonUtil.getPersistence().add(dataObject);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Error in setting role for user");
         var5.printStackTrace();
      }

      return true;
   }

   private static void addUserPersonalRow(Long loginId) {
      try {
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         Row row = new Row("ADMPUsersPersonal");
         row.set("LOGIN_ID", loginId);
         if (loginId != 1L) {
            ArrayList<String> adminDetail = new ArrayList<>();
            adminDetail.add("DATE_FORMAT");
            adminDetail.add("TIME_FORMAT");
            Hashtable adminDetails = UserUtil.getUserPersonal(1L, adminDetail);
            row.set("DATE_FORMAT", (String)adminDetails.get("DATE_FORMAT"));
            row.set("TIME_FORMAT", (String)adminDetails.get("TIME_FORMAT"));
            row.set("FLAT_UI_CSS", null);
            row.set("THEME_COLOR", null);
            row.set("FLAT_UI_THEME", null);
         }

         dataObject.addRow(row);
         CommonUtil.getPersistence().add(dataObject);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Error in adding UserPersonalRow");
         var5.printStackTrace();
      }
   }

   public static int getADMPUsersCount() {
      int i = 0;
      Connection connection = null;
      DataSet dataSet = null;

      try {
         Table baseTable = Table.getTable("AaaLogin");
         Table joinTable = Table.getTable("ADMPUsersRoleMapping");
         SelectQuery query = new SelectQueryImpl(baseTable);
         Join join = new Join(baseTable, joinTable, new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 1);
         query.addJoin(join);
         Column countColumn = Column.getColumn(null, "*");
         query.addSelectColumn(countColumn.count());
         RelationalAPI relationalAPI = RelationalAPI.getInstance();
         connection = relationalAPI.getConnection();
         dataSet = relationalAPI.executeQuery(query, connection);

         while (dataSet.next()) {
            i = (Integer)dataSet.getValue(1) - 1;
         }
      } catch (Exception var17) {
         logger.log(Level.SEVERE, "Error in getting Help desk user count");
         var17.printStackTrace();
      } finally {
         try {
            if (dataSet != null) {
               dataSet.close();
            }

            if (connection != null) {
               connection.close();
            }
         } catch (SQLException var16) {
         }
      }

      return i;
   }

   public static void setUserPersonalDetails(Long loginId, String columnName, String loginPassword) {
      try {
         UpdateQuery updateQuery = new UpdateQueryImpl("ADMPUsersPersonal");
         Criteria criteria = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), loginId, 0);
         DataObject dob = CommonUtil.getPersistence().get("ADMPUsersPersonal", criteria);
         updateQuery.setCriteria(criteria);
         updateQuery.setUpdateColumn(columnName, loginPassword);
         CommonUtil.getPersistence().update(updateQuery);
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Error in setting UserPersonalDetails");
         var6.printStackTrace();
      }
   }

   public static String getUserPersonalDetails(Long loginId, String columnName) {
      String columnValue = "";

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADMPUsersPersonal", criteria);
         Row row = dataObject.getRow("ADMPUsersPersonal");
         if (row.get(columnName) != null) {
            columnValue = row.get(columnName).toString();
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Error in getting UserPersonalDetails");
         var6.printStackTrace();
      }

      return columnValue;
   }

   public static ArrayList getOUList(Long loginId) {
      ArrayList ouList = new ArrayList();

      try {
         SelectQuery query = new SelectQueryImpl(Table.getTable("ADSMOUDetails"));
         query.addSelectColumn(Column.getColumn("ADSMOUDetails", "*"));
         DataObject roleObj = CommonUtil.getPersistence().get(query);
         Iterator it = roleObj.getRows("ADSMOUDetails");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            ouList.add(r.get("DISTINGUISHED_NAME"));
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return ouList;
   }

   public static String getUserCredential(Long loginId, String columnName) {
      String columnValue = "";

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADMPUsersRoleMapping", "LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("ADMPUsersRoleMapping", criteria);
         Row row = dataObject.getRow("ADMPUsersRoleMapping");
         if (row != null && row.get(columnName) != null) {
            columnValue = row.get(columnName).toString();
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Error in getting getUserCredential");
         var6.printStackTrace();
      }

      return columnValue;
   }

   public static boolean deleteADMPUser(Long loginID) {
      try {
         Criteria selectCriteria = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginID, 0);
         selectCriteria = selectCriteria.and(new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), 1L, 1));
         DataObject dataObject = CommonUtil.getPersistence().get("AaaLogin", selectCriteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getRow("AaaLogin");
            Long userID = (Long)row.get("USER_ID");
            Criteria criteria = new Criteria(Column.getColumn("AaaUser", "USER_ID"), userID, 0);
            CommonUtil.getPersistence().delete(criteria);
            return true;
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Error in deleting helpdesk user");
         var6.printStackTrace();
      }

      return false;
   }

   public static void deleteDomainADMPusers(String domainFlatName) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainFlatName, 0);
         DataObject dataObject = CommonUtil.getPersistence().get("AaaLogin", criteria);
         if (!dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows("AaaLogin");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               Long loginId = (Long)row.get("LOGIN_ID");
               deleteADMPUser(loginId);
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Error in deleting helpdesk users of domain : " + domainFlatName);
         var6.printStackTrace();
      }
   }

   public static void validateUserPersonalDetails(Long loginId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence().get("ADMPUsersPersonal", criteria);
         if (obj.isEmpty()) {
            addUserPersonalRow(loginId);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static boolean isDomainUserTechnician(Long loginId) {
      boolean status = false;

      try {
         String domainName = DomainHandler.getDomainName(loginId, "LOGIN_ID");
         if (domainName != null && !domainName.equals("ADSelfService Plus Authentication")) {
            Long roleId = ADMPRoleHandler.getRoleIdForUser(loginId);
            if (!roleId.equals(10000L)) {
               status = true;
            }
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return status;
   }

   public static boolean isDomainUser(Long loginId) {
      boolean status = false;

      try {
         Long roleId = ADMPRoleHandler.getRoleIdForUser(loginId);
         if (roleId.equals(10000L)) {
            status = true;
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return status;
   }

   public static boolean isValidUser() {
      boolean status = true;

      try {
         int count = ADMPRoleHandler.noOfHelpDesk();
         String string = CommonUtil.getLicenseProperty("HelpDeskUsers", "NumberOfUsers");
         if (string == null) {
            string = "0";
         }

         int noOfUsers = Integer.parseInt(string);
         if (count > noOfUsers) {
            status = false;
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return status;
   }

   public static Long getLoginId(String loginName, String domainName) {
      Long loginId = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "NAME"), loginName, 0);
         crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
         DataObject o = CommonUtil.getPersistence().get("AaaLogin", crit);
         if (!o.isEmpty()) {
            Row r = o.getFirstRow("AaaLogin");
            loginId = (Long)r.get("LOGIN_ID");
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return loginId;
   }

   public static Long getUserLoginId(HttpServletRequest request) {
      HttpSession session = request.getSession();
      return (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
   }
}
