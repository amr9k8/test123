package com.manageengine.adssp.server.authentication;

import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.internal.UniqueValueHolder;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.exception.ADSSPException;
import com.manageengine.adssp.server.exception.NativeException;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.idmf.fw.api.IDMAPIFactory;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class ADSSPUserHandler implements ADSSPAuthConstants {
   private static Logger logger = Logger.getLogger(ADSSPUserHandler.class.getName());

   public static String getUserCredential(Long loginId, String columnName) {
      String columnValue = "";

      try {
         Criteria criteria = new Criteria(Column.getColumn("ADMPUsersRoleMapping", "LOGIN_ID"), loginId, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADMPUsersRoleMapping", criteria);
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

   public static Long getLoginId(String loginName, String domainName) {
      Long loginId = null;

      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "NAME"), loginName, 0);
         crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
         DataObject o = CommonUtil.getPersistence(new boolean[0]).get("AaaLogin", crit);
         if (!o.isEmpty()) {
            Row r = o.getFirstRow("AaaLogin");
            loginId = (Long)r.get("LOGIN_ID");
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return loginId;
   }

   public static boolean deleteADSSPUser(Long loginID) {
      try {
         Criteria selectCriteria = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginID, 0);
         selectCriteria = selectCriteria.and(new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), 1L, 1));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("AaaLogin", selectCriteria);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getRow("AaaLogin");
            Long userID = (Long)row.get("USER_ID");
            Criteria criteria = new Criteria(Column.getColumn("AaaUser", "USER_ID"), userID, 0);
            CommonUtil.getPersistence(new boolean[0]).delete(criteria);
            return true;
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Error in deleting helpdesk user");
         var6.printStackTrace();
      }

      return false;
   }

   public static void deleteDomainADSSPusers(String domainFlatName) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainFlatName, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("AaaLogin", criteria);
         if (!dataObject.isEmpty()) {
            Iterator iterator = dataObject.getRows("AaaLogin");

            while (iterator.hasNext()) {
               Row row = (Row)iterator.next();
               Long loginId = (Long)row.get("LOGIN_ID");
               deleteADSSPUser(loginId);
            }
         }
      } catch (Exception var6) {
         logger.log(Level.SEVERE, "Error in deleting helpdesk users of domain : " + domainFlatName);
         var6.printStackTrace();
      }
   }

   public static Long addDomainUserTechnician(
      Properties userProperty, String domainName, boolean adminUser, Long roleID, String credential, boolean isWorkgroupEnabled
   ) throws Exception {
      Long loginId = null;

      try {
         Long mLiteRoleId = AuthUtil.getRoleId("Administrator");
         loginId = addADUser(userProperty, domainName, adminUser, mLiteRoleId);
         List<Long> rolesList = new ArrayList<>();
         rolesList.add(roleID);
         rolesList.add(ADSSPRoleHandler.getRoleIdForRole("SelfService Portal"));
         setRolesForUser(loginId, rolesList, credential, isWorkgroupEnabled);
         LicenseUtil.consumeDefaultUserLicenseIfNot(loginId);
         addUserPersonalRow(loginId);
      } catch (NativeException var9) {
         var9.printStackTrace();
         throw new ADSSPException(var9.getExceptionMsg());
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return loginId;
   }

   public static Long addDomainUser(String loginName, String domainName) throws Exception {
      return addDomainUser(loginName, domainName, null);
   }

   public static Long addDomainUser(String loginName, String domainName, Integer licenseComponent) throws Exception {
      try {
         LicenseUtil.isUserCountExceeded(licenseComponent);
      } catch (Exception var7) {
         throw new ADSSPException("adssp.exception.java.license.license_exceeded_contact_admin");
      }

      Long loginId = null;

      try {
         String[] props = new String[]{"sAMAccountName", "name", "displayName", "mail", "givenName", "initials", "sn"};
         Properties properties = UserUtil.getUserObjectDetails(loginName, domainName, props);
         return addDomainUser(properties, domainName, licenseComponent);
      } catch (Exception var6) {
         var6.printStackTrace();
         throw new ADSSPException(var6.getMessage());
      }
   }

   public static Long addDomainUser(Properties properties, String domainName) throws Exception {
      return addDomainUser(properties, domainName, null);
   }

   public static Long addDomainUser(Properties properties, String domainName, Integer licenseComponent) throws Exception {
      Long loginId = null;

      try {
         if (properties != null && !properties.isEmpty()) {
            Long mLiteRoleId = AuthUtil.getRoleId("DomainUser");
            loginId = addADUser(properties, domainName, false, mLiteRoleId);
            setRoleForUser(loginId, new Long(10000L), "false");
            LicenseUtil.consumeDefaultUserLicenseIfNot(loginId, licenseComponent);
            addUserPersonalRow(loginId);
            return loginId;
         } else {
            throw new ADSSPException("adssp.exception.java.userh_user_not_found");
         }
      } catch (Exception var5) {
         var5.printStackTrace();
         throw new ADSSPException(var5.getMessage());
      }
   }

   public static Long addLocalUser(Properties properties, String domainName) throws Exception {
      try {
         LicenseUtil.isEMFAUserCountExceeded();
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "ADSSPUserHandler :: addLocalUser :: licence count is exceeded " + var3);
         throw new ADSSPException("adssp.exception.java.license.license_exceeded_contact_admin");
      }

      properties.put("ADMP_ROLE_ID", ADSSPRoleHandler.DOMAIN_USER_ROLE_ID);
      Long loginId = addUserDetailsInAAATable(properties, domainName, AuthUtil.getRoleId("DomainUser"), (String)properties.get("name"));
      if (loginId == null) {
         logger.log(Level.SEVERE, "ADSSPUserHandler :: addLocalUser :: error occurred while create local user");
         throw new Exception("adssp.configuration.self_service.local_user_mfa.user_creation_failed");
      } else {
         LicenseUtil.consumeDefaultUserLicenseIfNot(loginId, LicenseComponentUtil.LICENSE_COMPONENT.ENDPOINT_MFA.getComponentId());
         addUserPersonalRow(loginId);
         return loginId;
      }
   }

   private static Long addADUser(String userDN, String domainName, boolean adminUser, Long roleId) throws Exception {
      Properties properties = getUserDetails(userDN, domainName);
      return addADUser(properties, domainName, adminUser, roleId);
   }

   private static Long addADUser(Properties properties, String domainName, boolean adminUser, Long roleId) throws Exception {
      Long loginId = null;
      if (properties != null) {
         String loginName = properties.getProperty("sAMAccountName");
         loginId = addUserDetailsInAAATable(properties, domainName, roleId, loginName);
         EnrollmentHandler.updateEnrollmentType(loginId, 0L, null, false);
      }

      return loginId;
   }

   private static boolean setRolesForUser(Long loginId, List<Long> rolesIDList, String credential, Boolean isWorkgroupEnabled) {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();

         for (Long roleId : rolesIDList) {
            Row row = new Row("ADMPUsersRoleMapping");
            row.set("LOGIN_ID", loginId);
            row.set("ADMP_ROLE_ID", roleId);
            row.set("USER_CREDENTIAL", credential);
            dataObject.addRow(row);
            if (!ADSSPRoleHandler.DOMAIN_USER_ROLE_ID.equals(roleId) && isWorkgroupEnabled) {
               Row directoryPermissionsRow = new Row("SSPDirectoryPermissions");
               directoryPermissionsRow.set("USER_PERMISSION_UNIQUE_ID", row.get("UNIQUE_ID"));
               directoryPermissionsRow.set("DIRECTORY_NAME", "localusers.domain");
               dataObject.addRow(directoryPermissionsRow);
            }
         }

         CommonUtil.getPersistence(new boolean[0]).add(dataObject);
         return true;
      } catch (Exception var9) {
         var9.printStackTrace();
         return false;
      }
   }

   private static boolean setRoleForUser(Long loginId, Long roleID, String credential) {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row row = new Row("ADMPUsersRoleMapping");
         row.set("LOGIN_ID", loginId);
         row.set("ADMP_ROLE_ID", roleID);
         row.set("USER_CREDENTIAL", credential);
         dataObject.addRow(row);
         CommonUtil.getPersistence(new boolean[0]).add(dataObject);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Error in setting role for user");
         var5.printStackTrace();
      }

      return true;
   }

   public static Properties getUserDetails(String userDN, String domainName) throws Exception {
      new Properties();
      ArrayList attributeList = new ArrayList();

      for (String string : ADMP_USER_LDAP_ATTRIBUTES) {
         attributeList.add(string);
      }

      Properties properties = ADHandler.getObjectProperties(domainName, 1L, userDN, attributeList);

      for (String string : ADMP_USER_LDAP_ATTRIBUTES) {
         if (properties.get(string) != null) {
            ArrayList list = (ArrayList)properties.get(string);
            properties.setProperty(string, list.get(0).toString());
         } else {
            properties.setProperty(string, "-");
         }
      }

      return properties;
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
            if (!ADSSPRoleHandler.DOMAIN_USER_ROLE_ID.equals(properties.get("ADMP_ROLE_ID"))
               && properties.get("IS_WORKGROUP_ENABLED") != null
               && (Boolean)properties.get("IS_WORKGROUP_ENABLED")) {
               Row directoryPermissionsRow = new Row("SSPDirectoryPermissions");
               directoryPermissionsRow.set("USER_PERMISSION_UNIQUE_ID", admpuserrolemapping.get("UNIQUE_ID"));
               directoryPermissionsRow.set("DIRECTORY_NAME", "localusers.domain");
               dobj.addRow(directoryPermissionsRow);
            }
         }

         AuthUtil.createUserAccount(dobj);
         logger.log(Level.INFO, "Successfully Created Account for HelpDesk user : " + loginName + " of " + domainName + " domain");
      } catch (Exception var17) {
         logger.log(Level.INFO, "Errror : " + var17);
         logger.log(Level.INFO, "Problem in creating account : " + loginName + " of " + domainName + " domain ");
      }

      logger.log(Level.INFO, "   addUserDetailsInAAATable Ending....");
      return (Long)loginId.getValue();
   }

   private static void addUserPersonalRow(Long loginId) {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).constructDataObject();
         Row row = new Row("ADMPUsersPersonal");
         row.set("LOGIN_ID", loginId);
         if (loginId != 1L) {
            ArrayList<String> adminDetail = new ArrayList<>();
            adminDetail.add("DATE_FORMAT");
            adminDetail.add("TIME_FORMAT");
            JSONObject adminDetails = UserUtil.getUserPersonal(1L, adminDetail);
            row.set("DATE_FORMAT", adminDetails.optString("DATE_FORMAT", null));
            row.set("TIME_FORMAT", adminDetails.optString("TIME_FORMAT", null));
            row.set("FLAT_UI_CSS", null);
            row.set("THEME_COLOR", null);
            row.set("FLAT_UI_THEME", null);
         }

         dataObject.addRow(row);
         CommonUtil.getPersistence(new boolean[0]).add(dataObject);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Error in adding UserPersonalRow");
         var5.printStackTrace();
      }
   }

   public static Long getUserLoginId(HttpServletRequest request) {
      HttpSession session = request.getSession();
      return (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
   }

   public static void validateUserPersonalDetails(Long loginId) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("ADMPUsersPersonal", "LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("ADMPUsersPersonal", criteria);
         if (obj.isEmpty()) {
            addUserPersonalRow(loginId);
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }
   }

   public static Hashtable getUser(Long loginId) {
      Hashtable hash = new Hashtable();

      try {
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "LOGIN_ID"), loginId, 0);
         DataObject obj = CommonUtil.getPersistence(new boolean[0]).get("AaaLogin", crit);
         Row userRow = obj.getFirstRow("AaaLogin");
         hash.put("NAME", userRow.get("NAME"));
         hash.put("DOMAIN_NAME", userRow.get("DOMAINNAME"));
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return hash;
   }

   public static JSONObject getLogonUserDetails(Long loginId) {
      JSONObject userDetails = new JSONObject();

      try {
         userDetails.put("LOGIN_ID", loginId);
         userDetails.put("LOGON_NAME", getUser(loginId).get("NAME").toString());
         userDetails.put("DOMAIN_NAME", getUser(loginId).get("DOMAIN_NAME").toString());
         IDMAPIFactory.getInstance();
         userDetails.put("DIRECTORY_TYPE_ID", IDMAPIFactory.getIdmApplicationsImpl().getDefaultDirectoryTypeId());
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return userDetails;
   }
}
