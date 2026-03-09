package com.adventnet.authentication.util;

import com.adventnet.audit.Audit;
import com.adventnet.audit.AuditException;
import com.adventnet.authentication.Credential;
import com.adventnet.authentication.PAM;
import com.adventnet.authentication.PasswordException;
import com.adventnet.authentication.internal.WritableCredential;
import com.adventnet.authentication.rememberme.RememberMeService;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.PersistenceInitializer;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.ReadOnlyPersistence;
import com.adventnet.persistence.Row;
import com.zoho.authentication.AuthHandler;
import com.zoho.mickey.bean.BeanHelper;
import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.UnsupportedEncodingException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.apache.commons.codec.binary.Base64;
import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.lang3.StringUtils;
import org.mindrot.jbcrypt.BCrypt;

public class AuthUtil {
   private static final Logger LOGGER = Logger.getLogger(AuthUtil.class.getName());
   private static Audit auditInstance = null;
   public static RememberMeService rememberMeService = null;
   private static String serverName;
   public static String ENCODING_FORMAT = "ISO-8859-1";
   private static byte[] encoding = new byte[]{
      65,
      66,
      67,
      68,
      69,
      70,
      71,
      72,
      73,
      74,
      75,
      76,
      77,
      78,
      79,
      80,
      81,
      82,
      83,
      84,
      85,
      86,
      87,
      88,
      89,
      90,
      97,
      98,
      99,
      100,
      101,
      102,
      103,
      104,
      105,
      106,
      107,
      108,
      109,
      110,
      111,
      112,
      113,
      114,
      115,
      116,
      117,
      118,
      119,
      120,
      121,
      122,
      48,
      49,
      50,
      51,
      52,
      53,
      54,
      55,
      56,
      57,
      43,
      47,
      61
   };
   private static AuthUtil.CredentialStack credentialStack = new AuthUtil.CredentialStack();
   private static String defaultAuthRule = null;
   private static AuthHandler authHandler;

   public static void clearCookies(HttpServletRequest hreq, HttpServletResponse hres, String[] cookieArr) {
      List cookieList = Arrays.asList(cookieArr);
      Cookie[] cookies = hreq.getCookies();
      int len = cookies == null ? 0 : cookies.length;
      Cookie cookie = null;

      for (int i = 0; i < len; i++) {
         cookie = cookies[i];
         if (cookieList.contains(cookie.getName())) {
            cookie.setMaxAge(0);
            LOGGER.log(Level.FINE, "removed cookie : {0} with value : {1}", new Object[]{cookie.getName(), cookie.getValue()});
            hres.addCookie(cookie);
         }
      }
   }

   public static String getLocalHostName() {
      String hostName = "unknown";

      try {
         hostName = InetAddress.getLocalHost().getHostName();
      } catch (Exception var2) {
         LOGGER.log(Level.SEVERE, "Exception occured while using InetAddress.getLocalHost", (Throwable)var2);
      }

      return hostName;
   }

   public static Long getUserId(String loginName) throws DataAccessException {
      String domainName = null;
      Credential credential = getUserCredential();
      if (credential != null) {
         domainName = credential.getDomainName();
      }

      return getUserId(loginName, domainName);
   }

   public static Long getUserId(String loginName, String domainName) throws DataAccessException {
      try {
         try {
            domainName = domainName != null && domainName.trim().length() != 0
               ? domainName
               : (String)MetaDataUtil.getTableDefinitionByName("AaaLogin").getColumnDefinitionByName("DOMAINNAME").getDefaultValue();
         } catch (MetaDataException var5) {
            LOGGER.info("Exception occured while obtaining default of [AAALOGIN.DOMAINNAME]");
            var5.printStackTrace();
         }

         ReadOnlyPersistence rp = BeanHelper.getCachedPersistenceBean();
         Criteria c = new Criteria(Column.getColumn("AaaLogin", "NAME"), loginName, 0, false);
         c = c.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
         DataObject aaaLoginDO = rp.get("AaaLogin", c);
         return (Long)aaaLoginDO.getRow("AaaLogin").get(2);
      } catch (Exception var6) {
         throw new DataAccessException("Exception occured while fetching userID for loginName :: [" + loginName + "] and domainName :: [" + domainName + "]");
      }
   }

   public static Long getServiceId(String serviceName) throws DataAccessException {
      return (Long)AuthDBUtil.getObject("AaaService", "SERVICE_ID", "NAME", serviceName);
   }

   public static Long getAccountProfileId(String profileName) throws DataAccessException {
      return (Long)AuthDBUtil.getObject("AaaAccAdminProfile", "ACCOUNTPROFILE_ID", "NAME", profileName);
   }

   public static Long getPasswordProfileId(String profileName) throws DataAccessException {
      return (Long)AuthDBUtil.getObject("AaaPasswordProfile", "PASSWDPROFILE_ID", "NAME", profileName);
   }

   public static Long getRoleId(String roleName) throws DataAccessException {
      return (Long)AuthDBUtil.getObject("AaaRole", "ROLE_ID", "NAME", roleName);
   }

   public static String getEmailId(Long userId) throws DataAccessException {
      Long contactInfoId = (Long)AuthDBUtil.getObject("AaaUserContactInfo", "CONTACTINFO_ID", "USER_ID", userId);
      return (String)AuthDBUtil.getObject("AaaContactInfo", "EMAILID", "CONTACTINFO_ID", contactInfoId);
   }

   public static Long getAccountId(String loginName, String serviceName) throws DataAccessException {
      return getAccountId(loginName, serviceName, null);
   }

   public static Long getAccountId(String loginName, String serviceName, String domainName) throws DataAccessException {
      try {
         domainName = domainName != null && domainName.trim().length() != 0
            ? domainName
            : (String)MetaDataUtil.getTableDefinitionByName("AaaLogin").getColumnDefinitionByName("DOMAINNAME").getDefaultValue();
      } catch (MetaDataException var7) {
         LOGGER.info("Exception occured while obtaining default of [AAALOGIN.DOMAINNAME]");
         var7.printStackTrace();
      }

      Criteria criteria = new Criteria(Column.getColumn("AaaLogin", "NAME"), loginName, 0, false);
      criteria = criteria.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
      criteria = criteria.and(Column.getColumn("AaaService", "NAME"), serviceName, 0);
      DataObject dobj = null;

      try {
         dobj = DataAccess.get("AaaAccount", criteria);
      } catch (Exception var6) {
         throw new DataAccessException("Exception occured while fetching dataobject", var6);
      }

      Row accRow = dobj.getFirstRow("AaaAccount");
      return (Long)accRow.get("ACCOUNT_ID");
   }

   public static DataObject validateAndUpdateAccountDO(DataObject accountDO) throws DataAccessException, PasswordException {
      int workload = 0;
      LOGGER.log(Level.FINEST, "createUserAccount invoked with dataobject : {0}", accountDO);
      Iterator accItr = accountDO.getRows("AaaAccount");
      int numOfAcc = getCount(accItr);
      Credential credential = getUserCredential();
      if (credential != null) {
         validateForAccountCreation(credential.getAccountId(), numOfAcc);
      }

      List requiredTables = Arrays.asList("AaaUser", "AaaLogin", "AaaAccount", "AaaPassword", "AaaAccPassword");
      List tablesFromDO = accountDO.getTableNames();
      if (!tablesFromDO.containsAll(requiredTables)) {
         throw new DataAccessException("In sufficient data for creating an account, required tables in dataobject " + requiredTables);
      } else {
         long now = System.currentTimeMillis();
         Row userRow = accountDO.getFirstRow("AaaUser");
         userRow.set("CREATEDTIME", new Long(now));
         Row userStatusRow = new Row("AaaUserStatus");
         userStatusRow.set("USER_ID", userRow.get("USER_ID"));
         userStatusRow.set("STATUS", "ACTIVE");
         userStatusRow.set("UPDATEDTIME", new Long(now));
         accountDO.addRow(userStatusRow);
         Row loginRow = accountDO.getFirstRow("AaaLogin");

         try {
            String domain = (String)loginRow.get("DOMAINNAME");
            loginRow.set(
               "DOMAINNAME",
               domain != null && domain.trim().length() != 0
                  ? domain
                  : (String)MetaDataUtil.getTableDefinitionByName("AaaLogin").getColumnDefinitionByName("DOMAINNAME").getDefaultValue()
            );
         } catch (MetaDataException var29) {
            throw new DataAccessException("Exception occured while obtaining default value of [AAALOGIN.DOMAINNAME]" + var29);
         }

         Criteria c = new Criteria(Column.getColumn("AaaLogin", "NAME"), loginRow.get("NAME"), 0, false);
         c = c.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), loginRow.get("DOMAINNAME"), 0, false));
         DataObject dobj = DataAccess.get("AaaLogin", c);
         if (!dobj.isEmpty()) {
            LOGGER.log(
               Level.SEVERE,
               "Could not create new User :: {0}, as the user with given LoginName and DomainName already exists",
               new Object[]{loginRow.get("NAME")}
            );
            throw new DataAccessException(
               "Could not create new User ::"
                  + loginRow.get("NAME")
                  + ", as the given LoginName and DomainName :: "
                  + loginRow.get("DOMAINNAME")
                  + "already exists"
            );
         } else {
            if (loginRow.get("USER_ID") == null) {
               loginRow.set("USER_ID", userRow.get("USER_ID"));
               accountDO.updateRow(loginRow);
            }

            accItr = accountDO.getRows("AaaAccount");
            Row accountRow = null;
            List serviceIds = new ArrayList();

            while (accItr.hasNext()) {
               accountRow = (Row)accItr.next();
               serviceIds.add(accountRow.get("SERVICE_ID"));
               if (accountRow.get("LOGIN_ID") == null) {
                  accountRow.set("LOGIN_ID", loginRow.get("LOGIN_ID"));
               }

               accountRow.set("CREATEDTIME", new Long(now));
               accountDO.updateRow(accountRow);
               Row accOwnerProfileRow = null;

               try {
                  accOwnerProfileRow = accountDO.getFirstRow("AaaAccOwnerProfile", accountRow);
               } catch (DataAccessException var28) {
               }

               if (accOwnerProfileRow == null) {
                  accOwnerProfileRow = new Row("AaaAccOwnerProfile");
                  accOwnerProfileRow.set("ACCOUNT_ID", accountRow.get("ACCOUNT_ID"));
                  accOwnerProfileRow.set("ALLOWED_SUBACCOUNT", new Integer(0));
                  accountDO.addRow(accOwnerProfileRow);
               }

               if (!accountDO.containsTable("AaaAccountOwner") && credential != null) {
                  Row accOwnerRow = new Row("AaaAccountOwner");
                  accOwnerRow.set("ACCOUNT_ID", accountRow.get("ACCOUNT_ID"));
                  accOwnerRow.set("OWNERACCOUNT_ID", credential.getAccountId());
                  accountDO.addRow(accOwnerRow);
               }

               String accAdminProfile = (String)AuthDBUtil.getObject("AaaAccAdminProfile", "NAME", "ACCOUNTPROFILE_ID", accountRow.get("ACCOUNTPROFILE_ID"));
               Row accStatusRow = constructAccStatusRow(accountRow, accAdminProfile);
               accountDO.addRow(accStatusRow);
            }

            Iterator passItr = accountDO.getRows("AaaPassword");
            Row passwordRow = null;

            while (passItr.hasNext()) {
               passwordRow = (Row)passItr.next();
               Long passRuleId = (Long)passwordRow.get("PASSWDRULE_ID");
               Long passProfileId = (Long)passwordRow.get("PASSWDPROFILE_ID");
               if (passRuleId == null) {
                  String[] serviceNames = getServiceNames(serviceIds);
                  passRuleId = getCompatiblePassRuleId(serviceNames);
                  passwordRow.set("PASSWDRULE_ID", passRuleId);
               }

               Row passRuleRow = AuthDBUtil.getRowMatching("AaaPasswordRule", "PASSWDRULE_ID", passRuleId);
               validateForPasswordRule((String)loginRow.get("NAME"), (String)passwordRow.get("PASSWORD"), passRuleRow);
               String passwordProfile = (String)AuthDBUtil.getObject("AaaPasswordProfile", "NAME", "PASSWDPROFILE_ID", passProfileId);
               Row passProfileRow = AuthDBUtil.getRowMatching("AaaPasswordProfile", "NAME", passwordProfile);
               Object workFactor = passProfileRow.get("FACTOR");
               if (passwordRow.getString("ALGORITHM").equalsIgnoreCase("MD5")) {
                  LOGGER.log(Level.INFO, "algorithm used to hash password should be bcrypt, hence updating algorithm as bcrypt");
                  passwordRow.set("ALGORITHM", "bcrypt");
               }

               if (workFactor != null && Integer.parseInt(workFactor.toString()) > 0) {
                  workload = Integer.parseInt(workFactor.toString());
               } else {
                  workload = PAM.workload;
               }

               String algorithm = passwordRow.getString("ALGORITHM");
               String salt = algorithm.equalsIgnoreCase("bcrypt") ? BCrypt.gensalt(workload) : getAuthHandler().generateSalt(algorithm);
               String encPass = getEncryptedPassword((String)passwordRow.get("PASSWORD"), salt, (String)passwordRow.get("ALGORITHM"));
               passwordRow.set("PASSWORD", encPass);
               passwordRow.set("FACTOR", workload);
               passwordRow.set("ALGORITHM", passwordRow.get("ALGORITHM"));
               passwordRow.set("CREATEDTIME", new Long(now));
               passwordRow.set("SALT", salt);
               accountDO.updateRow(passwordRow);
               Row passStatusRow = constructPassStatusRow(passwordRow, passwordProfile);
               accountDO.addRow(passStatusRow);
            }

            LOGGER.log(Level.FINEST, "account validated dataobject is : {0}", accountDO);
            return accountDO;
         }
      }
   }

   public static DataObject createUserAccount(DataObject accountDO) throws DataAccessException, PasswordException {
      DataObject addedDO = BeanHelper.getPersistenceBean().add(validateAndUpdateAccountDO(accountDO));
      LOGGER.log(Level.FINEST, "account added successfully");
      return addedDO;
   }

   public static String getPasswordRuleAsString(String ruleName) throws DataAccessException {
      Row passRuleRow = AuthDBUtil.getRowMatching("AaaPasswordRule", "NAME", ruleName);
      int minLen = (Integer)passRuleRow.get("MIN_LENGTH");
      int maxLen = (Integer)passRuleRow.get("MAX_LENGTH");
      boolean loginNameIndep = (Boolean)passRuleRow.get("LOGINNAME_INDEPNDT");
      StringBuffer sb = new StringBuffer();
      sb.append("length ( " + minLen + " to " + maxLen + ")");
      if (loginNameIndep) {
         sb.append(", should not be same as loginname");
      }

      return sb.toString();
   }

   public static Long getCompatiblePassRuleId(String[] services) throws DataAccessException {
      int servicesLen = services.length;
      SelectQuery sq = new SelectQueryImpl(Table.getTable("AaaServicePasswordRule"));
      sq.addSelectColumn(Column.getColumn(null, "*"));
      sq.addJoin(new Join("AaaServicePasswordRule", "AaaService", new String[]{"SERVICE_ID"}, new String[]{"SERVICE_ID"}, 2));
      sq.addJoin(new Join("AaaServicePasswordRule", "AaaPasswordRule", new String[]{"PASSWDRULE_ID"}, new String[]{"PASSWDRULE_ID"}, 2));
      sq.setCriteria(new Criteria(Column.getColumn("AaaService", "NAME"), services, 8));
      DataObject dobj = null;

      try {
         dobj = DataAccess.get(sq);
      } catch (Exception var9) {
         throw new DataAccessException("Exception occured while fetching dataobject", var9);
      }

      Iterator itr = dobj.getRows("AaaPasswordRule");
      int count = getCount(itr);
      if (count == 0 || count > 1) {
         LOGGER.log(Level.FINEST, "more than one password rule obtained. so use password rule mapped to service System");
         SelectQuery clonedSq = (SelectQuery)sq.clone();
         clonedSq.setCriteria(new Criteria(Column.getColumn("AaaService", "NAME"), "System", 0));

         try {
            dobj = DataAccess.get(clonedSq);
         } catch (Exception var8) {
            throw new DataAccessException("Exception occured while fetching dataobject", var8);
         }
      }

      Row passRuleRow = dobj.getFirstRow("AaaPasswordRule");
      LOGGER.log(Level.FINEST, "passwordrule row obtained matching services : {0} is : {1}", new Object[]{services, passRuleRow});
      return (Long)passRuleRow.get("PASSWDRULE_ID");
   }

   public static void createAuditRecord(DataObject dobj, Properties prop) throws AuditException {
      LOGGER.log(Level.FINEST, "createAuditRecord invoked with dataobject : {0}", dobj);
      if (auditInstance == null) {
         auditInstance = Audit.getInstance("Authentication");
      }

      auditInstance.createAuditRecord(dobj, prop);
   }

   public static DataObject constructAuditRecordDO(String loginname, String service, String hostname, String result, String operationname, Properties prop) {
      try {
         Row auditRecordRow = new Row("AuditRecord");
         auditRecordRow.set("PRINCIPAL", loginname);
         auditRecordRow.set("RECORDTYPE", "OperationAuditRecord");
         auditRecordRow.set("TIMESTAMP", new Long(System.currentTimeMillis()));
         Row operAuditRecordRow = new Row("OperationAuditRecord");
         operAuditRecordRow.set("AUDITID", auditRecordRow.get("AUDITID"));
         operAuditRecordRow.set("HOSTNAME", hostname);
         operAuditRecordRow.set("OPERATIONNAME", operationname);
         operAuditRecordRow.set("RESOURCENAME", service);
         operAuditRecordRow.set("RESULT", result);
         operAuditRecordRow.set("STARTTIME", new Long(System.currentTimeMillis()));
         operAuditRecordRow.set("COMPLETIONTIME", new Long(System.currentTimeMillis()));
         DataObject auditRecordDO = DataAccess.constructDataObject();
         auditRecordDO.addRow(auditRecordRow);
         auditRecordDO.addRow(operAuditRecordRow);
         return auditRecordDO;
      } catch (Exception var9) {
         LOGGER.log(Level.FINEST, "Exception occured while constructing audit record", (Throwable)var9);
         return null;
      }
   }

   /** @deprecated */
   public static void changePassword(String loginName, String serviceName, String oldPassword, String newPasswd, String domainName) throws PasswordException {
      try {
         domainName = domainName != null && domainName.trim().length() != 0
            ? domainName
            : (String)MetaDataUtil.getTableDefinitionByName("AaaLogin").getColumnDefinitionByName("DOMAINNAME").getDefaultValue();
      } catch (MetaDataException var6) {
         LOGGER.info("Exception occured while obtaining default of [AAALOGIN.DOMAINNAME]");
         var6.printStackTrace();
      }

      changePassword(loginName, serviceName, oldPassword, newPasswd, false, domainName, false);
   }

   /** @deprecated */
   public static void changePassword(String loginName, String serviceName, String oldPassword, String newPasswd) throws PasswordException {
      String domainName = null;

      try {
         domainName = (String)MetaDataUtil.getTableDefinitionByName("AaaLogin").getColumnDefinitionByName("DOMAINNAME").getDefaultValue();
      } catch (MetaDataException var6) {
         LOGGER.info("Exception occured while obtaining default of [AAALOGIN.DOMAINNAME]");
         var6.printStackTrace();
      }

      changePassword(loginName, serviceName, oldPassword, newPasswd, false, domainName, false);
   }

   /** @deprecated */
   public static void changePassword(String loginName, String serviceName, String newPasswd) throws PasswordException {
      String domainName = null;

      try {
         domainName = (String)MetaDataUtil.getTableDefinitionByName("AaaLogin").getColumnDefinitionByName("DOMAINNAME").getDefaultValue();
      } catch (MetaDataException var5) {
         LOGGER.info("Exception occured while obtaining default of [AAALOGIN.DOMAINNAME]");
         var5.printStackTrace();
      }

      changePassword(loginName, serviceName, null, newPasswd, true, domainName, false);
   }

   /** @deprecated */
   public static void changePasswordForUser(String loginName, String serviceName, String oldPassword, String newPasswd, String domainName) throws PasswordException {
      changePasswordForUser(loginName, serviceName, oldPassword, newPasswd, domainName, false);
   }

   public static void changePasswordForUser(
      String loginName, String serviceName, String oldPassword, String newPasswd, String domainName, boolean changePasswordOnLogin
   ) throws PasswordException {
      try {
         domainName = domainName != null && domainName.trim().length() != 0
            ? domainName
            : (String)MetaDataUtil.getTableDefinitionByName("AaaLogin").getColumnDefinitionByName("DOMAINNAME").getDefaultValue();
      } catch (MetaDataException var7) {
         LOGGER.info("Exception occured while obtaining default of [AAALOGIN.DOMAINNAME]");
         var7.printStackTrace();
      }

      changePassword(loginName, serviceName, oldPassword, newPasswd, oldPassword == null, domainName, changePasswordOnLogin);
   }

   private static String[] getServiceNames(List serviceIds) {
      String[] serviceNames = new String[serviceIds.size()];

      try {
         Criteria criteria = new Criteria(Column.getColumn("AaaService", "SERVICE_ID"), serviceIds.toArray(), 8);
         DataObject dobj = DataAccess.get("AaaService", criteria);
         Iterator itr = dobj.getRows("AaaService");
         Row serviceRow = null;

         for (int i = 0; itr.hasNext(); i++) {
            serviceRow = (Row)itr.next();
            serviceNames[i] = (String)serviceRow.get("NAME");
         }
      } catch (DataAccessException var7) {
         LOGGER.log(Level.FINEST, "DataAccessException ocured while fetching service names from ids ", (Throwable)var7);
      }

      return serviceNames;
   }

   private static void validateForAccountCreation(Long accountId, int numOfAccToCreate) throws DataAccessException {
      SelectQuery sq = new SelectQueryImpl(Table.getTable("AaaAccount", "parentAcc"));
      sq.addSelectColumn(Column.getColumn(null, "*"));
      sq.addJoin(new Join("AaaAccount", "AaaAccountOwner", new String[]{"ACCOUNT_ID"}, new String[]{"OWNERACCOUNT_ID"}, "parentAcc", "AaaAccountOwner", 1));
      sq.addJoin(new Join("AaaAccountOwner", "AaaAccount", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, "AaaAccountOwner", "childAcc", 1));
      sq.addJoin(new Join("AaaAccount", "AaaAccOwnerProfile", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, "parentAcc", "AaaAccOwnerProfile", 1));
      Criteria criteria = new Criteria(Column.getColumn("parentAcc", "ACCOUNT_ID"), accountId, 0);
      sq.setCriteria(criteria);
      DataObject dobj = DataAccess.get(sq);
      LOGGER.log(Level.FINEST, "DataObject fetched for childaccounts : {0}", dobj);
      if (dobj.containsTable("AaaAccOwnerProfile")) {
         Row accOwnerProfileRow = dobj.getFirstRow("AaaAccOwnerProfile");
         int allowedSubAcc = (Integer)accOwnerProfileRow.get("ALLOWED_SUBACCOUNT");
         if (allowedSubAcc != -1) {
            Iterator itr = dobj.getRows("childAcc");
            int noOfChildAccAvble = getCount(itr);
            if (allowedSubAcc < noOfChildAccAvble + numOfAccToCreate) {
               LOGGER.log(
                  Level.WARNING,
                  "user permitted to add only {0} accounts. Already {1} created",
                  new Object[]{new Integer(allowedSubAcc), new Integer(noOfChildAccAvble)}
               );
               throw new DataAccessException("Not permitted to add more than [" + allowedSubAcc + "] user accounts");
            }
         }
      } else {
         throw new DataAccessException("No account profile configured");
      }
   }

   private static void changePassword(
      String loginName, String serviceName, String oldPasswd, String newPasswd, boolean asAdmin, String domainName, boolean changePasswordOnLogin
   ) throws PasswordException {
      try {
         DataObject accountDO = AuthDBUtil.getAccountPasswordDO(loginName, serviceName, domainName);
         String message = null;
         long now = System.currentTimeMillis();
         int workload = 0;
         if (accountDO.isEmpty()) {
            message = "No account configured for user : " + loginName + " to access service : " + serviceName;
            LOGGER.log(Level.FINEST, message);
            throw new PasswordException(message);
         } else {
            Row passRow = accountDO.getFirstRow("currentPass");
            Row passProfileRow = accountDO.getFirstRow("AaaPasswordProfile");
            Row passRuleRow = accountDO.getFirstRow("AaaPasswordRule");
            Row passStatusRow = accountDO.getFirstRow("currentPassStatus");
            if (!asAdmin) {
               validateOldPassword(passRow, oldPasswd);
            }

            validateForPasswordRule(loginName, newPasswd, passRuleRow);
            int oldpass_remembered = (Integer)passProfileRow.get("NUMOF_OLDPASSWD");
            if (oldpass_remembered != -1) {
               Iterator oldPassItr = accountDO.getRows("oldPass");
               if (!asAdmin) {
                  if (oldPasswd.equals(newPasswd)) {
                     throw new PasswordException("New password cannot be same as old password");
                  }

                  long passwordMinAge = TimeUnit.DAYS.toMillis(accountDO.getFirstRow("AaaPasswordProfile").getInt("PASSWORD_MIN_AGE").intValue());
                  validateNewPassword(oldPassItr, newPasswd, passwordMinAge);
               }

               Row newOldPassRow = new Row("AaaPassword");
               newOldPassRow.set("ALGORITHM", passRow.get("ALGORITHM"));
               newOldPassRow.set("CREATEDTIME", passRow.get("CREATEDTIME"));
               newOldPassRow.set("PASSWDPROFILE_ID", passRow.get("PASSWDPROFILE_ID"));
               newOldPassRow.set("PASSWDRULE_ID", passRow.get("PASSWDRULE_ID"));
               newOldPassRow.set("PASSWORD", passRow.get("PASSWORD"));
               newOldPassRow.set("SALT", passRow.get("SALT"));
               accountDO.addRow(newOldPassRow);
               Row newOldPasswordStatusRow = new Row("AaaPasswordStatus");
               newOldPasswordStatusRow.set("PASSWORD_ID", newOldPassRow.get("PASSWORD_ID"));
               newOldPasswordStatusRow.set("STATUS", "OLD");
               newOldPasswordStatusRow.set("AFTEREXP_LOGIN", passStatusRow.get("AFTEREXP_LOGIN"));
               newOldPasswordStatusRow.set("EXPIREAT", passStatusRow.get("EXPIREAT"));
               newOldPasswordStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
               newOldPasswordStatusRow.set("CHANGE_PWD_ON_LOGIN", passStatusRow.get("CHANGE_PWD_ON_LOGIN"));
               accountDO.addRow(newOldPasswordStatusRow);
               Row accPassRow = accountDO.getFirstRow("AaaAccPassword");
               Row newAccOldPassRow = new Row("AaaAccOldPassword");
               newAccOldPassRow.set("ACCOUNT_ID", accPassRow.get("ACCOUNT_ID"));
               newAccOldPassRow.set("OLDPASSWORD_ID", newOldPassRow.get("PASSWORD_ID"));
               accountDO.addRow(newAccOldPassRow);
            }

            String algorithm = (String)passRow.get("ALGORITHM");
            Object workFactor = passRow.get("FACTOR");
            if (workFactor != null && Integer.parseInt(workFactor.toString()) > 0) {
               workload = Integer.parseInt(workFactor.toString());
            } else {
               workload = PAM.workload;
            }

            String salt = algorithm.equalsIgnoreCase("bcrypt")
               ? BCrypt.gensalt(workload)
               : (algorithm.equalsIgnoreCase("MD5") ? String.valueOf(now) : getAuthHandler().generateSalt(algorithm));
            String pass = getEncryptedPassword(newPasswd, salt, algorithm);
            passRow.set("CREATEDTIME", new Long(now));
            passRow.set("PASSWORD", pass);
            passRow.set("SALT", salt);
            accountDO.updateRow(passRow);
            int expPeriod = (Integer)passProfileRow.get("EXP_AFTER");
            long expAt = -1L;
            if (expPeriod != -1) {
               expAt = now + expPeriod * 24 * 60 * 60 * 1000L;
            }

            passStatusRow.set("AFTEREXP_LOGIN", new Integer(0));
            passStatusRow.set("EXPIREAT", new Long(expAt));
            passStatusRow.set("STATUS", "ACTIVE");
            passStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
            passStatusRow.set("CHANGE_PWD_ON_LOGIN", changePasswordOnLogin);
            accountDO.updateRow(passStatusRow);
            removeInvalidOldPasswords(accountDO, (Integer)passProfileRow.get("NUMOF_OLDPASSWD"));
            BeanHelper.getPurePersistenceBean().update(accountDO);
         }
      } catch (DataAccessException var24) {
         LOGGER.log(Level.SEVERE, "DataAccessException occured while trying to changed password ", (Throwable)var24);
         throw new PasswordException("Error occured while trying to change password");
      }
   }

   public static void validateForPasswordRule(String loginName, String newPasswd, Row passRuleRow) throws PasswordException {
      int minLen = (Integer)passRuleRow.get("MIN_LENGTH");
      int maxLen = (Integer)passRuleRow.get("MAX_LENGTH");
      boolean loginNameIndep = (Boolean)passRuleRow.get("LOGINNAME_INDEPNDT");
      boolean beginWithLetter = (Boolean)passRuleRow.get("BEGINWITH_LETTER");
      int numOfSplchars = (Integer)passRuleRow.get("NUMOF_SPLCHAR");
      boolean reqMixedCase = (Boolean)passRuleRow.get("REQ_MIXEDCASE");
      int currSize = newPasswd.length();
      if (currSize < minLen) {
         throw new PasswordException("Length of the new password is smaller than expected value of : " + minLen);
      } else if (currSize > maxLen) {
         throw new PasswordException("Length of the new password is greater than expected value of : " + maxLen);
      } else if (loginNameIndep && loginName.equals(newPasswd)) {
         throw new PasswordException("password cannot be the same as loginname");
      } else if (beginWithLetter && !Character.isAlphabetic(newPasswd.charAt(0))) {
         throw new PasswordException("password should begin with an alphabet");
      } else if (numOfSplchars > 0 && newPasswd.replaceAll("\\p{Alnum}", "").length() < numOfSplchars) {
         throw new PasswordException("password should at least have " + numOfSplchars + " special characters");
      } else if (reqMixedCase && (newPasswd.equals(newPasswd.toLowerCase()) || newPasswd.equals(newPasswd.toUpperCase()))) {
         throw new PasswordException("password should have both upper and lower case letters");
      }
   }

   private static void removeInvalidOldPasswords(DataObject passDO, int oldPasswordsReq) {
      try {
         int numOfOldPwds = passDO.size("oldPass");
         if (oldPasswordsReq == -1 || numOfOldPwds + 1 <= oldPasswordsReq) {
            return;
         }

         long passwordMinAge = TimeUnit.DAYS.toMillis(passDO.getFirstRow("AaaPasswordProfile").getInt("PASSWORD_MIN_AGE").intValue());
         passDO.getRowsAsStream("oldPass").filter(row -> {
            return passwordMinAge + row.getLong("CREATEDTIME") < System.currentTimeMillis();
         }).sorted(Comparator.comparingLong(row -> {
            return row.getLong("CREATEDTIME");
         })).forEachOrdered(row -> {
            if (passDO.size("oldPass") > oldPasswordsReq - 1) {
               try {
                  LOGGER.log(Level.FINEST, "Deleting old password : {0}", row);
                  passDO.deleteRow(row);
               } catch (DataAccessException var4) {
                  LOGGER.log(Level.SEVERE, "DataAccessException occured while trying to remove invalid old password", (Throwable)var4);
               }
            }
         });
      } catch (DataAccessException var5) {
         LOGGER.log(Level.SEVERE, "DataAccessException occured while trying to remove invalid old password", (Throwable)var5);
      }
   }

   private static void validateOldPassword(Row passRow, String oldPasswd) throws PasswordException {
      String salt = (String)passRow.get("SALT");
      String algorithm = (String)passRow.get("ALGORITHM");
      String password = (String)passRow.get("PASSWORD");
      String oldPasswordEnc = getEncryptedPassword(oldPasswd, salt, algorithm);
      LOGGER.log(Level.FINEST, "encrypted oldpassword : {0}", oldPasswordEnc);
      if (!password.equals(oldPasswordEnc)) {
         LOGGER.log(Level.FINEST, "old password specified does not match with the value in db");
         throw new PasswordException("Old password specified does not match");
      }
   }

   private static void validateNewPassword(Iterator oldPassItr, String newPassword, long passwordMinAge) throws PasswordException {
      Row oldPassRow = null;
      String oldPasswd = null;
      String salt = null;

      while (oldPassItr.hasNext()) {
         oldPassRow = (Row)oldPassItr.next();
         salt = (String)oldPassRow.get("SALT");
         oldPasswd = (String)oldPassRow.get("PASSWORD");
         String algorithm = (String)oldPassRow.get("ALGORITHM");
         if (Long.sum(oldPassRow.getLong("CREATEDTIME"), passwordMinAge) > System.currentTimeMillis()
            && getEncryptedPassword(newPassword, salt, algorithm).equals(oldPasswd)) {
            throw new PasswordException("new password matches one of old password");
         }
      }
   }

   private static Row constructPassStatusRow(Row passwordRow, String passwordProfile) throws DataAccessException {
      Row passProfileRow = AuthDBUtil.getRowMatching("AaaPasswordProfile", "NAME", passwordProfile);
      int expPeriod = (Integer)passProfileRow.get("EXP_AFTER");
      long expAt = -1L;
      if (expPeriod != -1) {
         long createdTime = (Long)passwordRow.get("CREATEDTIME");
         expAt = createdTime + expPeriod * 24 * 60 * 60 * 1000L;
      }

      Row passwordStatusRow = new Row("AaaPasswordStatus");
      passwordStatusRow.set("PASSWORD_ID", passwordRow.get("PASSWORD_ID"));
      passwordStatusRow.set("STATUS", "NEW");
      passwordStatusRow.set("EXPIREAT", new Long(expAt));
      passwordStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
      LOGGER.log(Level.FINEST, "password status row constructed is : {0}", passwordStatusRow);
      return passwordStatusRow;
   }

   private static Row constructAccStatusRow(Row accountRow, String accAdminProfile) throws DataAccessException {
      Row accProfileRow = AuthDBUtil.getRowMatching("AaaAccAdminProfile", "NAME", accAdminProfile);
      int expPeriod = (Integer)accProfileRow.get("EXP_AFTER");
      long expAt = -1L;
      if (expPeriod != -1) {
         long createdTime = (Long)accountRow.get("CREATEDTIME");
         expAt = createdTime + expPeriod * 24 * 60 * 60 * 1000L;
      }

      Row accStatusRow = new Row("AaaAccountStatus");
      accStatusRow.set("ACCOUNT_ID", accountRow.get("ACCOUNT_ID"));
      accStatusRow.set("STATUS", "NEW");
      accStatusRow.set("EXPIREAT", new Long(expAt));
      accStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
      LOGGER.log(Level.FINEST, "account status row constructed is : {0}", new Object[]{accStatusRow});
      return accStatusRow;
   }

   private static int getCount(Iterator itr) {
      int count = 0;

      while (itr.hasNext()) {
         count++;
         itr.next();
      }

      return count;
   }

   private static int byte1(byte[] buf, int offset) {
      return (buf[offset] & 252) >> 2;
   }

   private static int byte2(byte[] buf, int offset) {
      return (buf[offset] & 3) << 4 | (buf[offset + 1] & 240) >>> 4;
   }

   private static int byte3(byte[] buf, int offset) {
      return (buf[offset + 1] & 15) << 2 | (buf[offset + 2] & 192) >>> 6;
   }

   private static int byte4(byte[] buf, int offset) {
      return buf[offset + 2] & 63;
   }

   private static void process(InputStream in, OutputStream out) throws IOException {
      byte[] buffer = new byte[1024];
      int read = -1;
      int offset = 0;
      int count = 0;

      while ((read = in.read(buffer, offset, 1024 - offset)) > 0) {
         if (read >= 3) {
            read += offset;

            for (var12 = 0; var12 + 3 <= read; var12 += 3) {
               int c1 = byte1(buffer, var12);
               int c2 = byte2(buffer, var12);
               int c3 = byte3(buffer, var12);
               int c4 = byte4(buffer, var12);
               switch (count) {
                  case 73:
                     out.write(encoding[c1]);
                     out.write(encoding[c2]);
                     out.write(encoding[c3]);
                     out.write(10);
                     out.write(encoding[c4]);
                     count = 1;
                     break;
                  case 74:
                     out.write(encoding[c1]);
                     out.write(encoding[c2]);
                     out.write(10);
                     out.write(encoding[c3]);
                     out.write(encoding[c4]);
                     count = 2;
                     break;
                  case 75:
                     out.write(encoding[c1]);
                     out.write(10);
                     out.write(encoding[c2]);
                     out.write(encoding[c3]);
                     out.write(encoding[c4]);
                     count = 3;
                     break;
                  case 76:
                     out.write(10);
                     out.write(encoding[c1]);
                     out.write(encoding[c2]);
                     out.write(encoding[c3]);
                     out.write(encoding[c4]);
                     count = 4;
                     break;
                  default:
                     out.write(encoding[c1]);
                     out.write(encoding[c2]);
                     out.write(encoding[c3]);
                     out.write(encoding[c4]);
                     count += 4;
               }
            }

            for (int i = 0; i < 3; i++) {
               buffer[i] = i < read - var12 ? buffer[var12 + i] : 0;
            }

            offset = read - var12;
         } else {
            offset += read;
         }
      }

      switch (offset) {
         case 1:
            out.write(encoding[byte1(buffer, 0)]);
            out.write(encoding[byte2(buffer, 0)]);
            out.write(61);
            out.write(61);
            break;
         case 2:
            out.write(encoding[byte1(buffer, 0)]);
            out.write(encoding[byte2(buffer, 0)]);
            out.write(encoding[byte3(buffer, 0)]);
            out.write(61);
      }
   }

   public static byte[] convertToByteArray(String str) {
      byte[] pass = null;

      try {
         pass = str.getBytes(ENCODING_FORMAT);
      } catch (Exception var3) {
         pass = str.getBytes();
      }

      return pass;
   }

   public static String convertToString(byte[] input) {
      String str = null;
      ByteArrayInputStream inputStream = null;
      ByteArrayOutputStream outputStream = null;

      try {
         inputStream = new ByteArrayInputStream(input);
         outputStream = new ByteArrayOutputStream();
         process(inputStream, outputStream);
         str = outputStream.toString(ENCODING_FORMAT);
      } catch (Exception var13) {
         LOGGER.log(Level.SEVERE, "Exception occured while converting byte [] to string : ", (Throwable)var13);
      } finally {
         try {
            if (inputStream != null) {
               inputStream.close();
            }

            if (outputStream != null) {
               outputStream.close();
            }
         } catch (IOException var12) {
            LOGGER.log(Level.SEVERE, "IOException occured while closing input and output streams", (Throwable)var12);
         }
      }

      return str;
   }

   public static String getEncryptedPassword(String password, String salt) {
      return getEncryptedPassword(password, salt, "MD5");
   }

   public static String getEncryptedPassword(String password, String salt, String algorithm) {
      return getAuthHandler().getHashedPassword(password, salt, algorithm);
   }

   public static void setUserCredential(Credential credential) {
      LOGGER.log(Level.FINEST, "setUserCredential invoked : {0}", credential);
      credentialStack.push(credential);
   }

   public static Credential getUserCredential() {
      LOGGER.log(Level.FINEST, "getUserCredential invoked");
      return credentialStack.peek();
   }

   public static void flushCredentials() {
      LOGGER.log(Level.FINEST, "flushCredentials invoked");
      credentialStack.flush();
   }

   public static Credential transform(WritableCredential wcr) {
      if (wcr == null) {
         return null;
      } else {
         Credential cr = new Credential(
            wcr.getUserId(),
            wcr.getLoginId(),
            wcr.getAccountId(),
            wcr.getSessionId(),
            wcr.getLocaleId(),
            wcr.getLoginName(),
            wcr.getServiceName(),
            wcr.getHostName(),
            wcr.getTimeZone(),
            wcr.getLocale(),
            wcr.getRoles(),
            wcr.getDomainName()
         );
         String authRuleName = wcr.getAuthRuleName();
         if (authRuleName == null) {
            try {
               authRuleName = getDefaultAuthRule();
            } catch (Exception var4) {
               LOGGER.log(Level.WARNING, "Exception occured while finding the default auth rule ", (Throwable)var4);
            }
         }

         cr.setAuthRuleName(authRuleName);
         return cr;
      }
   }

   public static String encryptString(String string) {
      string = new StringBuffer().append(string).reverse().toString();
      int[] bits = new int[string.length()];
      StringBuffer whole = new StringBuffer();

      for (int k = 0; k < string.length(); k++) {
         bits[k] = string.charAt(k) - 28;
         StringBuffer temp3 = new StringBuffer().append(bits[k]);

         while (temp3.length() != 2) {
            temp3.insert(0, "0");
         }

         whole.append(temp3.toString());
      }

      string = whole.toString();
      return baseConvertor(string);
   }

   public static String decryptString(String encodedString) throws Exception {
      encodedString = baseDeconvertor(encodedString);
      StringBuffer temp2 = new StringBuffer().append(encodedString);
      String[] strbits = new String[temp2.length() / 2];
      int[] intbits = new int[temp2.length() / 2];
      StringBuffer fin = new StringBuffer();

      for (int k = 0; k < temp2.length() / 2; k++) {
         strbits[k] = temp2.toString().substring(2 * k, 2 * k + 2);
         intbits[k] = Integer.parseInt(strbits[k]) + 28;
         fin.append((char)intbits[k]);
      }

      fin = new StringBuffer().append(fin).reverse();
      return fin.toString();
   }

   private static String baseConvertor(String name1) {
      StringBuffer encoded = new StringBuffer();
      String[] base = new String[]{
         "0",
         "1",
         "2",
         "3",
         "4",
         "5",
         "6",
         "7",
         "8",
         "9",
         "a",
         "b",
         "c",
         "d",
         "e",
         "f",
         "g",
         "h",
         "i",
         "j",
         "k",
         "l",
         "m",
         "n",
         "o",
         "p",
         "q",
         "r",
         "s",
         "t",
         "u",
         "v",
         "w",
         "x",
         "y",
         "z",
         "A",
         "B",
         "C",
         "D",
         "E",
         "F",
         "G",
         "H",
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null
      };
      base[43] = "I";
      base[44] = "J";
      base[45] = "K";
      base[46] = "L";
      base[47] = "M";
      base[48] = "N";
      base[49] = "O";
      base[50] = "P";
      base[51] = "Q";
      base[52] = "R";
      base[53] = "S";
      base[54] = "T";
      base[55] = "U";
      base[56] = "V";
      base[57] = "W";
      base[58] = "X";
      base[59] = "Y";
      long quotient = 0L;
      long reminder = 0L;
      boolean check = false;
      int k1 = 0;
      new String(name1);

      for (int j1 = 0; j1 < name1.length(); j1++) {
         String fame = name1.substring(j1);
         StringBuffer part = new StringBuffer();
         int p = 0;
         k1 = 0;

         for (reminder = 0L; part.length() != 5 && k1 < fame.length(); k1++) {
            String test = fame.substring(p, k1 + 1);
            if (test.equals("0")) {
               part.append("0");
               p++;
            } else {
               quotient = Long.parseLong(test) / 60L;
               reminder = Long.parseLong(test) % 60L;
               StringBuffer elabtemp = new StringBuffer();
               if (quotient != 0L) {
                  elabtemp.append(quotient);
               }

               String elab = elabtemp.toString();
               StringBuffer temp1 = new StringBuffer();

               for (int q = 0; q < elab.length(); q++) {
                  if (elab.length() != q + 1 && !elab.substring(q, q + 1).equals("0") && Integer.parseInt(elab.substring(q, q + 2)) < 60) {
                     temp1.append(base[Integer.parseInt(elab.substring(q, q + 2))]);
                     q++;
                  } else {
                     temp1.append(Integer.parseInt(elab.substring(q, q + 1)));
                  }
               }

               if (temp1.length() == 5 - part.length() || k1 == fame.length() - 1) {
                  part.append(temp1.toString());
               }
            }
         }

         part.append(base[(int)reminder]);
         encoded.append(part.toString());
         j1 = j1 + k1 - 1;
      }

      String toBeReturned = encoded.toString();
      int triplepos = 0;

      while ((triplepos = toBeReturned.indexOf("000")) != -1) {
         toBeReturned = new StringBuffer(toBeReturned).replace(triplepos, triplepos + 3, "Z").toString();
      }

      return toBeReturned;
   }

   private static String baseDeconvertor(String input) throws Exception {
      String[] base = new String[]{
         "0",
         "1",
         "2",
         "3",
         "4",
         "5",
         "6",
         "7",
         "8",
         "9",
         "a",
         "b",
         "c",
         "d",
         "e",
         "f",
         "g",
         "h",
         "i",
         "j",
         "k",
         "l",
         "m",
         "n",
         "o",
         "p",
         "q",
         "r",
         "s",
         "t",
         "u",
         "v",
         "w",
         "x",
         "y",
         "z",
         "A",
         "B",
         "C",
         "D",
         "E",
         "F",
         "G",
         "H",
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null,
         null
      };
      base[43] = "I";
      base[44] = "J";
      base[45] = "K";
      base[46] = "L";
      base[47] = "M";
      base[48] = "N";
      base[49] = "O";
      base[50] = "P";
      base[51] = "Q";
      base[52] = "R";
      base[53] = "S";
      base[54] = "T";
      base[55] = "U";
      base[56] = "V";
      base[57] = "W";
      base[58] = "X";
      base[59] = "Y";
      int Zpos = 0;

      while ((Zpos = input.indexOf("Z")) != -1) {
         String temp1 = input.substring(0, Zpos);
         String temp2 = input.substring(Zpos + 1);
         input = temp1 + "000" + temp2;
      }

      StringBuffer answer = new StringBuffer();
      int k = 0;
      long reminder = 0L;

      for (int co = input.length() / 6; k < co; k++) {
         String part = input.substring(6 * k, 6 * k + 6);
         StringBuffer partnum = new StringBuffer();
         boolean startnum = false;

         for (int i = 0; i < 5; i++) {
            boolean isthere = false;

            for (int pos = 0; !isthere; pos++) {
               if (part.substring(i, i + 1).equals(base[pos])) {
                  isthere = true;
                  partnum.append(pos);
                  if (pos == 0) {
                     if (!startnum) {
                        answer.append("0");
                     }
                  } else {
                     startnum = true;
                  }
               }
            }
         }

         boolean isthere = false;

         for (int posx = 0; !isthere; posx++) {
            if (part.substring(5).equals(base[posx])) {
               isthere = true;
               reminder = posx;
            }
         }

         if (partnum.toString().equals("00000")) {
            if (reminder != 0L) {
               String tempo = new Long(reminder).toString();
               String temp1 = answer.toString().substring(0, answer.length() - tempo.length());
               answer = new StringBuffer(temp1).append(tempo);
            }
         } else {
            answer.append(Long.parseLong(partnum.toString()) * 60L + reminder);
         }
      }

      if (input.length() % 6 != 0) {
         String end = input.substring(6 * k);
         StringBuffer partnum = new StringBuffer();
         if (end.length() > 1) {
            int i = 0;
            boolean startnum = false;

            for (i = 0; i < end.length() - 1; i++) {
               boolean isthere = false;

               for (int posxx = 0; !isthere; posxx++) {
                  if (end.substring(i, i + 1).equals(base[posxx])) {
                     isthere = true;
                     partnum.append(posxx);
                     if (posxx == 0) {
                        if (!startnum) {
                           answer.append("0");
                        }
                     } else {
                        startnum = true;
                     }
                  }
               }
            }

            boolean isthere = false;

            for (int posxxx = 0; !isthere; posxxx++) {
               if (end.substring(i).equals(base[posxxx])) {
                  isthere = true;
                  reminder = posxxx;
               }
            }

            answer.append(Long.parseLong(partnum.toString()) * 60L + reminder);
         } else {
            boolean isthere = false;

            for (int posxxxx = 0; !isthere && posxxxx < base.length; posxxxx++) {
               if (end.equals(base[posxxxx])) {
                  isthere = true;
                  reminder = posxxxx;
               }
            }

            answer.append(reminder);
         }
      }

      return answer.toString();
   }

   public static String getTwoFactorImplName(Long userId) throws DataAccessException {
      return (String)AuthDBUtil.getObject("AaaUserTwoFactorDetails", "TWOFACTORAUTHIMPL", "USER_ID", userId);
   }

   public static boolean isTwofactorLoginEnabled(Long userId) {
      Boolean enabled = new Boolean(false);
      if (System.getProperty("2factor.auth") != null) {
         enabled = new Boolean(true);

         try {
            enabled = isEnabled(userId);
         } catch (Exception var3) {
            return enabled;
         }

         return enabled;
      } else {
         try {
            enabled = isEnabled(userId);
         } catch (Exception var4) {
            return enabled;
         }

         return enabled;
      }
   }

   public static Object createInstance(String className) {
      Class klass = null;
      Object obj = null;

      try {
         Thread currentThread = Thread.currentThread();
         ClassLoader loader = currentThread.getContextClassLoader();
         klass = loader.loadClass(className);
         return klass.newInstance();
      } catch (Exception var5) {
         var5.printStackTrace();
         throw new RuntimeException("Error In Creating Class" + className);
      }
   }

   public static Object getTwoFactorImpl(Long userId) throws Exception {
      if (!isTwofactorLoginEnabled(userId)) {
         return null;
      } else {
         String implementation = null;
         if (System.getProperty("2factor.auth") != null) {
            implementation = System.getProperty("2factor.auth");
         } else {
            try {
               if (!isTwofactorLoginEnabled(userId)) {
                  return null;
               }
            } catch (Exception var3) {
               LOGGER.log(Level.SEVERE, "Exception while reading db for userid" + userId);
            }
         }

         try {
            if (isTwofactorLoginEnabled(userId)) {
               implementation = getTwoFactorImplName(userId);
            }
         } catch (Exception var4) {
            if (implementation == null) {
               LOGGER.log(Level.WARNING, "Cannot find implementation class for userid {0}", userId);
               return null;
            }
         }

         return createInstance(implementation);
      }
   }

   private static boolean isEnabled(Long userId) throws Exception {
      Criteria c = new Criteria(Column.getColumn("AaaUserTwoFactorDetails", "USER_ID"), userId, 0);
      Row r = BeanHelper.getPersistenceBean().get("AaaUserTwoFactorDetails", c).getRow("AaaUserTwoFactorDetails");
      return r != null ? (Boolean)r.get("ENABLED") : false;
   }

   public static String getDomainController(String domain) {
      try {
         Table baseTable = Table.getTable("ActiveDirectoryInfo");
         SelectQuery query = new SelectQueryImpl(baseTable);
         Column confColumn = Column.getColumn("ActiveDirectoryInfo", "*");
         query.addSelectColumn(confColumn);
         Column col = Column.getColumn("ActiveDirectoryInfo", "DEFAULTDOMAIN");
         Criteria crit = new Criteria(col, domain, 0, false);
         query.setCriteria(crit);
         DataObject dob = BeanHelper.getPersistenceBean().get(query);
         Iterator it = dob.getRows("ActiveDirectoryInfo");
         String domainController = null;

         while (it.hasNext()) {
            Row rw = (Row)it.next();
            domainController = (String)rw.get("SERVERNAME");
         }

         return domainController;
      } catch (Exception var10) {
         return null;
      }
   }

   private static String etrim(String str) {
      int len = str.length();
      StringBuffer returnString = new StringBuffer();

      for (int i = 0; i < len; i++) {
         if (i % 2 == 0) {
            returnString.append(str.charAt(i));
         }
      }

      return returnString.toString();
   }

   @Deprecated
   public static void fixIENtlmPostProblem(HttpServletRequest request, HttpServletResponse response, byte[] msg) throws IOException {
      response.setStatus(401);
      request.setAttribute("NTLMAUTHEN", "success");
   }

   public static String getDefaultAuthRule() throws Exception {
      if (defaultAuthRule == null) {
         SelectQuery sq = QueryConstructor.get("AaaPamModule", (Criteria)null);
         sq.setRange(new Range(0, 1));
         sq.addSortColumn(new SortColumn(Column.getColumn("AaaPamModule", "PAMMODULE_ID"), true));
         LOGGER.log(Level.FINE, "Query constructed to fetch the default Authenticator is {0}", sq);
         DataObject dob = BeanHelper.getCachedPersistenceBean().get(sq);
         LOGGER.log(Level.FINE, "DataObject obtained for the default Authenticator is {0}", dob);
         defaultAuthRule = (String)dob.getFirstValue("AaaPamModule", "NAME");
         LOGGER.log(Level.FINE, "The default auth rule is {0}", defaultAuthRule);
      }

      return defaultAuthRule;
   }

   public static void unlockAccountForUser(String loginName, String domainName) throws Exception {
      unlockAccountForUser(loginName, domainName, "System");
   }

   public static void unlockAccountForUser(String loginName, String domainName, String serviceName) throws Exception {
      DataObject accountDO = AuthDBUtil.getAccountDO(loginName, serviceName, domainName);
      UpdateQuery uq = new UpdateQueryImpl("AaaAccBadLoginStatus");
      uq.setUpdateColumn("NUMOF_BADLOGIN", new Integer(0));
      uq.setCriteria(new Criteria(Column.getColumn("AaaAccBadLoginStatus", "ACCOUNT_ID"), accountDO.getRow("AaaAccount").get(1), 0));
      BeanHelper.getPurePersistenceBean().update(uq);
      Row passStatusRow = accountDO.getFirstRow("AaaPasswordStatus");
      passStatusRow.set("STATUS", "ACTIVE");
      passStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
      accountDO.updateRow(passStatusRow);
      BeanHelper.getPurePersistenceBean().update(accountDO);
      LOGGER.log(Level.FINEST, "password status updated from BADLOGIN to ACTIVE");
   }

   public static RememberMeService getRememberMeService() {
      if (rememberMeService != null) {
         return rememberMeService;
      } else {
         String rememberMeServiceImpl = null;

         try {
            rememberMeServiceImpl = PersistenceInitializer.getConfigurationValue("RememberMeHandler");
            if (rememberMeServiceImpl == null || rememberMeServiceImpl.isEmpty()) {
               rememberMeServiceImpl = "com.adventnet.authentication.rememberme.RememberMeServiceImpl";
            }

            LOGGER.log(Level.INFO, "rememberMeServiceImpl :: " + rememberMeServiceImpl);
            rememberMeService = (RememberMeService)Class.forName(rememberMeServiceImpl).newInstance();
         } catch (Exception var2) {
            var2.printStackTrace();
            throw new RuntimeException("exception occurred while initializing rememberMeService implementation class :: " + rememberMeServiceImpl);
         }

         return rememberMeService;
      }
   }

   public static String base64decode(String input) {
      return toStringUtf8(Base64.decodeBase64(toBytesUtf8(input)));
   }

   public static String base64encode(String input) {
      return toStringUtf8(Base64.encodeBase64(toBytesUtf8(input)));
   }

   private static String toStringUtf8(byte[] byteArray) {
      try {
         return new String(byteArray, "UTF-8");
      } catch (UnsupportedEncodingException var2) {
         throw new IllegalStateException(var2);
      }
   }

   private static byte[] toBytesUtf8(String str) {
      try {
         return str.getBytes("UTF-8");
      } catch (UnsupportedEncodingException var2) {
         throw new IllegalStateException(var2);
      }
   }

   public static String getCookieValue(HttpServletRequest request, String cookieName) {
      Cookie[] cookies = request.getCookies();
      if (cookies != null) {
         for (Cookie obj : cookies) {
            if (obj.getName().equals(cookieName)) {
               return obj.getValue();
            }
         }
      }

      return null;
   }

   public static boolean hasValidSessions(HttpServletRequest request) throws Exception {
      Long userId = getUserCredential() != null ? getUserCredential().getUserId() : -1L;
      if (userId != null && userId != -1L) {
         String ssoId = getCookieValue(request, System.getProperty("org.apache.catalina.authenticator.Constants.SSO_SESSION_COOKIE_NAME", "JSESSIONIDSSO"));
         if (ssoId != null && !ssoId.isEmpty()) {
            SelectQuery sq = new SelectQueryImpl(Table.getTable("AaaLogin"));
            sq.addSelectColumn(Column.getColumn("AaaAccHttpSession", "SESSION_ID"));
            sq.addJoin(new Join("AaaLogin", "AaaAccount", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
            sq.addJoin(new Join("AaaAccount", "AaaAccSession", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 2));
            sq.addJoin(new Join("AaaAccSession", "AaaAccHttpSession", new String[]{"SESSION_ID"}, new String[]{"SESSION_ID"}, 2));
            Criteria cri = new Criteria(Column.getColumn("AaaLogin", "USER_ID"), userId, 0);
            cri = cri.and(new Criteria(Column.getColumn("AaaAccHttpSession", "SSO_ID"), ssoId, 1));
            sq.setCriteria(cri);
            DataObject dObj = BeanHelper.getCachedPersistenceBean().get(sq);
            if (dObj.containsTable("AaaAccHttpSession")) {
               return true;
            } else {
               String rememberMeCookieName = PersistenceInitializer.getConfigurationValue("rememberMeCookieName");
               rememberMeCookieName = rememberMeCookieName != null ? rememberMeCookieName : "nks85rfb9";
               String cookieValue = getCookieValue(request, rememberMeCookieName);
               sq = new SelectQueryImpl(Table.getTable("AAARememberMeInfo"));
               sq.addSelectColumn(Column.getColumn("AAARememberMeInfo", "ID"));
               cri = new Criteria(Column.getColumn("AAARememberMeInfo", "USER_ID"), userId, 0);
               cri.and(new Criteria(Column.getColumn("AAARememberMeInfo", "TOKEN"), cookieValue, 1));
               sq.setCriteria(cri);
               dObj = BeanHelper.getCachedPersistenceBean().get(sq);
               return dObj.containsTable("AaaLogin");
            }
         } else {
            throw new Exception("request doesn't have sso cookie");
         }
      } else {
         throw new Exception("no active user present. User should be logged-in to know about his old sessions");
      }
   }

   public static void closeAllOtherSessions(HttpServletRequest request) throws Exception {
      Long userId = getUserCredential() != null ? getUserCredential().getUserId() : -1L;
      if (userId != null && userId != -1L) {
         String ssoId = getCookieValue(request, System.getProperty("org.apache.catalina.authenticator.Constants.SSO_SESSION_COOKIE_NAME", "JSESSIONIDSSO"));
         if (ssoId != null && !ssoId.isEmpty()) {
            String rememberMeCookieName = PersistenceInitializer.getConfigurationValue("rememberMeCookieName");
            rememberMeCookieName = rememberMeCookieName != null ? rememberMeCookieName : "nks85rfb9";
            closeSessions(userId, ssoId, getCookieValue(request, rememberMeCookieName));
         } else {
            throw new Exception("request doesn't have sso cookie");
         }
      } else {
         throw new Exception("no active user present. User should be logged-in to clear his old sessions");
      }
   }

   public static void closeAllSessions(String loginName, String domainName) throws Exception {
      closeAllSessions(getUserId(loginName, domainName));
   }

   public static void closeAllSessions(Long userId) throws Exception {
      if (userId != null && userId != -1L) {
         closeSessions(userId, null, null);
      } else {
         throw new Exception("userId is not valid.");
      }
   }

   private static void closeSessions(Long userId, String ssoId, String rememberMeCookie) throws Exception {
      DeleteQuery deleteQuery = new DeleteQueryImpl("AaaAccHttpSession");
      deleteQuery.addJoin(new Join("AaaAccHttpSession", "AaaAccSession", new String[]{"SESSION_ID"}, new String[]{"SESSION_ID"}, 2));
      deleteQuery.addJoin(new Join("AaaAccSession", "AaaAccount", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 2));
      deleteQuery.addJoin(new Join("AaaAccount", "AaaLogin", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
      Criteria cri = new Criteria(Column.getColumn("AaaLogin", "USER_ID"), userId, 0);
      if (ssoId != null) {
         cri = cri.and(new Criteria(Column.getColumn("AaaAccHttpSession", "SSO_ID"), ssoId, 1));
      }

      deleteQuery.setCriteria(cri);
      BeanHelper.getPersistenceBean().delete(deleteQuery);
      String rememberMeCookieName = PersistenceInitializer.getConfigurationValue("rememberMeCookieName");
      rememberMeCookieName = rememberMeCookieName != null ? rememberMeCookieName : "nks85rfb9";
      cri = new Criteria(Column.getColumn("AAARememberMeInfo", "USER_ID"), userId, 0);
      if (rememberMeCookie != null) {
         cri = cri.and(new Criteria(Column.getColumn("AAARememberMeInfo", "TOKEN"), DigestUtils.sha256Hex(base64decode(rememberMeCookie)), 1));
      }

      deleteQuery = new DeleteQueryImpl("AAARememberMeInfo");
      deleteQuery.setCriteria(cri);
      BeanHelper.getPersistenceBean().delete(deleteQuery);
   }

   public static AuthHandler getAuthHandler() {
      if (authHandler == null) {
         String authHandlerClass = PersistenceInitializer.getConfigurationValue("AuthHandler");
         if (authHandlerClass == null) {
            authHandlerClass = "com.zoho.authentication.DefaultAuthHandler";
         }

         try {
            authHandler = (AuthHandler)Class.forName(authHandlerClass).newInstance();
         } catch (IllegalAccessException | ClassNotFoundException | InstantiationException var2) {
            throw new RuntimeException("Unable to instantiate AuthHandler class :: " + authHandlerClass);
         }
      }

      return authHandler;
   }

   public static boolean shouldUserChangePassword(String loginName, String domainName) throws DataAccessException {
      return shouldUserChangePassword(loginName, "System", domainName);
   }

   public static boolean shouldUserChangePassword(String loginName, String serviceName, String domainName) throws DataAccessException {
      try {
         domainName = StringUtils.isEmpty(domainName)
            ? (String)MetaDataUtil.getTableDefinitionByName("AaaLogin").getColumnDefinitionByName("DOMAINNAME").getDefaultValue()
            : domainName;
      } catch (MetaDataException var4) {
         LOGGER.log(Level.INFO, "Exception occured while obtaining default of [AAALOGIN.DOMAINNAME]", (Throwable)var4);
      }

      DataObject accountDO = AuthDBUtil.getAccountDO(loginName, serviceName, domainName);
      return ((String)accountDO.getFirstValue("AaaPasswordStatus", "STATUS")).equals("NEW")
            && (Boolean)accountDO.getFirstValue("AaaPasswordProfile", "CHPASSWD_ONFL")
         || (Boolean)accountDO.getFirstValue("AaaPasswordStatus", "CHANGE_PWD_ON_LOGIN");
   }

   public static Object auditLoginStatus(
      String loginName, String serviceName, String domainName, AuthUtil.LOGIN_STATUS status, HttpServletRequest request, Long time
   ) throws DataAccessException {
      if (!status.equals(AuthUtil.LOGIN_STATUS.ACTIVE) && !status.equals(AuthUtil.LOGIN_STATUS.FAILED)) {
         throw new IllegalArgumentException("audit record can only be inserted for active or failed logins alone!!");
      } else {
         Long auditTime = time == null ? System.currentTimeMillis() : time;
         Row sessionRow = new Row("AaaAccSession");
         sessionRow.set("ACCOUNT_ID", getAccountId(loginName, serviceName, domainName));
         sessionRow.set("APPLICATION_HOST", request.getServerName());
         sessionRow.set("OPENTIME", status.equals(AuthUtil.LOGIN_STATUS.ACTIVE) ? auditTime : 0L);
         sessionRow.set("APPLICATION_SERVER", getServerName());
         if (status.equals(AuthUtil.LOGIN_STATUS.FAILED)) {
            sessionRow.set("CLOSETIME", auditTime);
         }

         sessionRow.set("USER_HOST", request.getRemoteAddr());
         sessionRow.set("USER_HOST_NAME", request.getRemoteHost());
         sessionRow.set("STATUS", status.toString());
         String authRuleName = StringUtils.isEmpty(request.getParameter("AUTHRULE_NAME"))
            ? (StringUtils.isEmpty((String)request.getAttribute("AUTHRULE_NAME")) ? "Authenticator" : (String)request.getAttribute("AUTHRULE_NAME"))
            : request.getParameter("AUTHRULE_NAME");
         sessionRow.set("AUTHENTICATOR", authRuleName);
         DataObject sessionDO = DataAccess.constructDataObject();
         sessionDO.addRow(sessionRow);
         return BeanHelper.getPurePersistenceBean().add(sessionDO).getRow("AaaAccSession").get("SESSION_ID");
      }
   }

   public static void updateBadLoginCount(String loginName, String serviceName, String domainName, HttpServletRequest request, Long time) {
      try {
         DataObject accountDO = AuthDBUtil.getAccountDO(loginName, serviceName, domainName);
         if (accountDO == null) {
            throw new IllegalArgumentException("No such user exists!!");
         }

         time = time == null ? System.currentTimeMillis() : time;
         Row accAdminProfileRow = accountDO.getFirstRow("AaaAccAdminProfile");
         Row pwdStatusRow = accountDO.getRow("AaaPasswordStatus");
         if (pwdStatusRow.get(4).equals("BADLOGIN")) {
            request.setAttribute("account_status", "BADLOGIN");
            request.setAttribute("login_attempts_left", 0);
            return;
         }

         int allowedBadLoginCount = accAdminProfileRow.getInt(10);
         Row badLoginRow = new Row("AaaAccBadLoginStatus");
         badLoginRow.set(1, accountDO.getFirstValue("AaaAccount", 1));
         badLoginRow.set(3, request.getRemoteAddr());
         badLoginRow.set(2, 1);
         badLoginRow.set(4, time);
         badLoginRow.set(5, request.getRemoteHost());
         accountDO.addRow(badLoginRow);
         int totalBadLogins = accountDO.size("AaaAccBadLoginStatus");
         if (allowedBadLoginCount >= 0 && totalBadLogins >= allowedBadLoginCount) {
            pwdStatusRow.set(4, "BADLOGIN");
            pwdStatusRow.set(5, time);
            accountDO.updateRow(pwdStatusRow);
         }

         int loginAttemptsLeft = allowedBadLoginCount - totalBadLogins;
         loginAttemptsLeft = loginAttemptsLeft < 0 ? 0 : loginAttemptsLeft;
         BeanHelper.getPersistenceBean().update(accountDO);
         request.setAttribute("account_status", pwdStatusRow.get("STATUS"));
         request.setAttribute("login_attempts_left", loginAttemptsLeft);
      } catch (Exception var12) {
         LOGGER.log(Level.WARNING, "Exception occured while updating BadLoginCount", (Throwable)var12);
      }
   }

   public static boolean isAccountLocked(String loginName, String serviceName, String domainName) {
      try {
         DataObject accountDO = AuthDBUtil.getAccountDO(loginName, serviceName, domainName);
         if (accountDO == null) {
            throw new IllegalArgumentException("No such user exists!!");
         }

         Row pstatusRow = accountDO.getRow("AaaPasswordStatus");
         if (pstatusRow != null && pstatusRow.get("STATUS").equals("BADLOGIN")) {
            int updateInterval = accountDO.getRow("AaaPasswordProfile").getInt("UPDATE_INTERVAL");
            long statusUpdatedTime = accountDO.getRow("AaaPasswordStatus").getLong("UPDATEDTIME");
            if (updateInterval == -1
               || updateInterval <= 0
               || Long.sum(statusUpdatedTime, TimeUnit.MINUTES.toMillis(updateInterval)) >= System.currentTimeMillis()) {
               return true;
            }

            Row passStatusRow = accountDO.getFirstRow("AaaPasswordStatus");
            passStatusRow.set("STATUS", "ACTIVE");
            passStatusRow.set("UPDATEDTIME", System.currentTimeMillis());
            accountDO.updateRow(passStatusRow);
            accountDO = BeanHelper.getPurePersistenceBean().update(accountDO);
         }
      } catch (DataAccessException var9) {
         LOGGER.log(Level.WARNING, "Exception occured while fetching account status", (Throwable)var9);
      }

      return false;
   }

   public static void removeBadLoginStatus(Long accountID) throws DataAccessException {
      UpdateQuery uq = new UpdateQueryImpl("AaaAccBadLoginStatus");
      uq.setUpdateColumn("NUMOF_BADLOGIN", new Integer(0));
      uq.setCriteria(new Criteria(Column.getColumn("AaaAccBadLoginStatus", "ACCOUNT_ID"), accountID, 0));
      BeanHelper.getPurePersistenceBean().update(uq);
   }

   public static void updateAuditSession(Long openTime, Long closeTime, AuthUtil.LOGIN_STATUS status, Object sessionID) {
      try {
         UpdateQuery updateSession = new UpdateQueryImpl("AaaAccSession");
         updateSession.setUpdateColumn("OPENTIME", openTime);
         updateSession.setUpdateColumn("CLOSETIME", closeTime);
         updateSession.setUpdateColumn("STATUS", status.toString());
         updateSession.setCriteria(new Criteria(Column.getColumn("AaaAccSession", "SESSION_ID"), sessionID, 0));
         BeanHelper.getPurePersistenceBean().update(updateSession);
      } catch (DataAccessException var5) {
         LOGGER.log(Level.WARNING, "Exception occurred while updating audit info", (Throwable)var5);
      }
   }

   public static String getServerName() {
      if (StringUtils.isNotEmpty(serverName)) {
         return serverName;
      } else {
         try {
            Process p = Runtime.getRuntime().exec("hostname");
            p.waitFor(1L, TimeUnit.MINUTES);

            try (
               InputStreamReader input = new InputStreamReader(p.getInputStream());
               BufferedReader reader = new BufferedReader(input);
            ) {
               serverName = reader.readLine();
            } finally {
               p.destroy();
            }
         } catch (InterruptedException | IOException var51) {
            LOGGER.log(Level.WARNING, "Exception occurred while getting server name", (Throwable)var51);
         }

         try {
            if (StringUtils.isEmpty(serverName)) {
               serverName = InetAddress.getLocalHost().getHostName();
            }
         } catch (UnknownHostException var46) {
            LOGGER.log(Level.WARNING, "Exception occurred while getting server name using InetAddress", (Throwable)var46);
            return "FAILED_TO_RETRIEVE";
         }

         return serverName;
      }
   }

   private static class CredentialStack extends ThreadLocal {
      private static final Logger LOGGER = Logger.getLogger(AuthUtil.CredentialStack.class.getName());

      private CredentialStack() {
      }

      @Override
      protected Object initialValue() {
         LOGGER.log(Level.FINEST, "initialValue invoked");
         return new ArrayList();
      }

      public void push(Credential credential) {
         ArrayList credentialStack = (ArrayList)super.get();
         credentialStack.add(credential);
      }

      public Credential pop() {
         ArrayList credentialStack = (ArrayList)super.get();
         int stackSize = credentialStack.size();
         LOGGER.log(Level.FINEST, "credentialStackSize in thread local is : {0}", new Integer(stackSize));
         int lastIndex = stackSize - 1;
         Credential credential = null;
         if (lastIndex >= 0) {
            credential = (Credential)credentialStack.remove(lastIndex);
         }

         return credential;
      }

      public Credential peek() {
         ArrayList credentialStack = (ArrayList)super.get();
         int stackSize = credentialStack.size();
         LOGGER.log(Level.FINEST, "credentialStackSize in thread local is : {0}", new Integer(stackSize));
         int lastIndex = stackSize - 1;
         Credential credential = null;
         if (lastIndex >= 0) {
            credential = (Credential)credentialStack.get(lastIndex);
         }

         return credential;
      }

      public void flush() {
         ArrayList credentialStack = (ArrayList)super.get();
         int size = credentialStack.size();
         LOGGER.log(Level.FINEST, "No of entries in stack to be cleaned = {0}", new Integer(size));
         credentialStack.clear();
      }
   }

   public static enum LOGIN_STATUS {
      ACTIVE,
      CLOSED,
      FAILED;
   }
}
