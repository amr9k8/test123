package com.adventnet.authentication.util;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.PasswordException;
import com.adventnet.authentication.internal.WritableCredential;
import com.adventnet.db.persistence.metadata.MetaDataException;
import com.adventnet.db.persistence.metadata.util.MetaDataUtil;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.Table;
import com.adventnet.ds.query.UpdateQuery;
import com.adventnet.ds.query.UpdateQueryImpl;
import com.adventnet.mfw.bean.BeanUtil;
import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.ReadOnlyPersistence;
import com.adventnet.persistence.Row;
import com.adventnet.persistence.WritableDataObject;
import com.adventnet.persistence.xml.Xml2DoConverter;
import com.zoho.mickey.MEHelper;
import com.zoho.mickey.bean.BeanHelper;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;

public class AuthDBUtil {
   private static Logger logger = Logger.getLogger(AuthDBUtil.class.getName());
   private static Map<String, ArrayList<Object>> sessionDetails = new ConcurrentHashMap<>();

   public static String getServiceNameForContext(String contextName) {
      String service = null;

      try {
         String context = null;
         if (contextName != null && !contextName.equals("")) {
            StringTokenizer tkzr = new StringTokenizer(contextName, "/");
            if (tkzr.hasMoreTokens()) {
               context = tkzr.nextToken();
            }
         } else {
            context = "/";
         }

         if (context == null) {
            logger.log(Level.SEVERE, "context name obtained is null, unable to get service name");
            return null;
         }

         DataObject dobj = BeanHelper.getCachedPersistenceBean()
            .getForPersonality("ServiceNameForContext", new Criteria(Column.getColumn("ModuleContext", "CONTEXT"), context, 0));
         service = (String)dobj.getFirstValue("AaaService", "NAME");
      } catch (DataAccessException var4) {
         logger.log(
            Level.FINER, "DataAccessException occured while trying to fetch service name for context : {0} - {1}", new Object[]{contextName, var4.getMessage()}
         );
      }

      if (service == null) {
         logger.log(Level.FINE, "service name obtained is null for context : {0}, using service System", contextName);
         service = "System";
      }

      return service;
   }

   public static void associateSsoSession(String ssoId, Credential credential) {
      associateSsoSession(null, ssoId, credential);
   }

   public static void associateSsoSession(String old_ssoId, String ssoId, Credential credential) {
      if (credential != null && ssoId != null) {
         AuthUtil.setUserCredential(credential);
         Object sessionId = credential.getSessionId();

         try {
            DataObject dobj = DataAccess.constructDataObject();
            if (ssoId != null && sessionId != null) {
               if (old_ssoId != null && sessionDetails.get(old_ssoId) != null) {
                  sessionDetails.put(ssoId, sessionDetails.remove(old_ssoId));
               }

               DataObject existingDobj = DataAccess.get("AaaAccHttpSession", new Criteria(Column.getColumn("AaaAccHttpSession", "SSO_ID"), old_ssoId, 0));
               if (sessionDetails.get(ssoId) == null && (existingDobj == null || existingDobj.isEmpty())) {
                  Row r = new Row("AaaAccHttpSession");
                  r.set("SESSION_ID", sessionId);
                  r.set("SSO_ID", ssoId);
                  dobj.addRow(r);
                  logger.log(Level.FINEST, "DataObject to add : {0}", dobj);
                  BeanHelper.getPersistenceBean().add(dobj);
                  if (MEHelper.isServerReadOnly()) {
                     ArrayList<Object> list = new ArrayList<>();
                     list.add(credential.getAccountId());
                     list.add(sessionId);
                     sessionDetails.put(ssoId, list);
                  }
               } else {
                  logger.log(Level.FINEST, "Existing dataObject :: " + existingDobj);
                  UpdateQuery update_ssoId = new UpdateQueryImpl("AaaAccHttpSession");
                  update_ssoId.setUpdateColumn("SSO_ID", ssoId);
                  update_ssoId.setCriteria(new Criteria(Column.getColumn("AaaAccHttpSession", "SSO_ID"), old_ssoId, 0));
                  BeanHelper.getPersistenceBean().update(update_ssoId);
               }
            } else {
               logger.log(Level.WARNING, "unable to map ssoid : {0} to sessionid : {1}", new Object[]{ssoId, sessionId});
            }
         } catch (DataAccessException var8) {
            logger.log(Level.SEVERE, "DataAccessException occured while mapping ssoid : {0} to sessionid : {1} - {2}", new Object[]{ssoId, sessionId, var8});
         }
      } else {
         logger.log(Level.SEVERE, "addUserCredential invoked with credential/ssoId as null, unable to map the ssoId to sessionid");
      }
   }

   public static void removeSession(String ssoID) {
      if (ssoID != null) {
         sessionDetails.remove(ssoID);
      }
   }

   public static Credential constructCredential(String loginName, String serviceName) {
      return constructCredential(loginName, serviceName, (String)null);
   }

   public static Credential constructCredential(String loginName, String serviceName, String domainName) {
      Credential cr = null;

      try {
         DataObject dobj = getAccountDO(loginName, serviceName, domainName);
         WritableCredential wcr = constructCredential(dobj);
         cr = AuthUtil.transform(wcr);
      } catch (DataAccessException var6) {
         String msg = "DataAcccessException occured while constructing credential for " + loginName + " serviceName " + serviceName;
         logger.log(Level.WARNING, msg);
         logger.log(Level.FINE, msg + "{0}", (Throwable)var6);
      }

      return cr;
   }

   public static WritableCredential constructCredential(DataObject accountDO) {
      WritableCredential wcr = new WritableCredential();

      try {
         Long userId = (Long)accountDO.getFirstValue("AaaLogin", "USER_ID");
         wcr.setUserId(userId);
         Long loginId = (Long)accountDO.getFirstValue("AaaLogin", "LOGIN_ID");
         wcr.setLoginId(loginId);
         Long accId = (Long)accountDO.getFirstValue("AaaAccount", "ACCOUNT_ID");
         wcr.setAccountId(accId);
         String loginName = (String)accountDO.getFirstValue("AaaLogin", "NAME");
         wcr.setLoginName(loginName);
         String serviceName = (String)accountDO.getFirstValue("AaaService", "NAME");
         wcr.setServiceName(serviceName);
         String domainName = (String)accountDO.getFirstValue("AaaLogin", 4);
         wcr.setDomainName(domainName);
         List roles = getAuthorizedRoles(accountDO);
         wcr.addRoles(roles);
         if (accountDO.containsTable("AaaUserProfile")) {
            Row userProfileRow = accountDO.getFirstRow("AaaUserProfile");
            String timezone = (String)userProfileRow.get("TIMEZONE");
            wcr.setTimeZone(timezone);
            String countryCode = (String)userProfileRow.get("COUNTRY_CODE");
            wcr.setCountryCode(countryCode);
            String langCode = (String)userProfileRow.get("LANGUAGE_CODE");
            wcr.setLangCode(langCode);
         }
      } catch (DataAccessException var13) {
         logger.log(Level.SEVERE, "Exception occured while constructing credential object for ssoId : {0}", var13.getMessage());
         logger.log(Level.FINEST, "DataAccessException occured while constructing credential for ssoId : ", (Throwable)var13);
      }

      return wcr;
   }

   public static Credential constructCredential(String contextname, String ssoId, HttpServletRequest request, List dynamicRoles) {
      Credential cr = null;

      try {
         String service = getServiceNameForContext(contextname);
         DataObject accountDO = getAccountDOForSSOID(ssoId, service);
         WritableCredential wcr = constructCredential(accountDO);
         if (dynamicRoles != null && !dynamicRoles.isEmpty()) {
            wcr.addRoles(dynamicRoles);
         }

         Object sessionId = sessionDetails.isEmpty() ? accountDO.getFirstValue("AaaAccSession", "SESSION_ID") : sessionDetails.get(ssoId).get(1);
         wcr.setSessionId(sessionId);
         String hostName = request.getRemoteHost();
         wcr.setHostName(hostName);
         cr = AuthUtil.transform(wcr);
      } catch (DataAccessException var10) {
         logger.log(Level.SEVERE, "Exception occured while constructing credential object for ssoId : {0}", var10.getMessage());
         logger.log(Level.FINEST, "DataAccessException occured while constructing credential for ssoId : {0}", (Throwable)var10);
      }

      return cr;
   }

   public static Credential constructCredential(String contextname, String ssoId, HttpServletRequest request) {
      return constructCredential(contextname, ssoId, request, null);
   }

   public static List getAuthorizedRoles(DataObject accountDO) throws DataAccessException {
      List roleList = getAccountAuthorizedRoles(accountDO);
      List impliedRoles = getImpliedRoles(roleList);
      roleList.addAll(impliedRoles);
      return roleList;
   }

   private static List getAccountAuthorizedRoles(DataObject accountDO) throws DataAccessException {
      List roleList = new ArrayList();

      try {
         if (accountDO.containsTable("AaaRole")) {
            Iterator it = accountDO.getRows("AaaRole");
            Row roleRow = null;

            while (it.hasNext()) {
               roleRow = (Row)it.next();
               roleList.add(roleRow.get("NAME"));
            }

            logger.log(Level.FINEST, "authorized roles : {0}", roleList);
         } else {
            logger.log(Level.FINEST, "account dataobject does not contain role table");
         }
      } catch (DataAccessException var4) {
         logger.log(Level.WARNING, "unable to fetch roles from the account dataobject : ", (Throwable)var4);
      }

      return roleList;
   }

   private static List getImpliedRoles(List roleList) throws DataAccessException {
      List impRoleList = new ArrayList();
      if (roleList != null && roleList.size() != 0) {
         SelectQuery sq = new SelectQueryImpl(Table.getTable("AaaRole", "impByRoleAlias"));
         sq.addSelectColumn(Column.getColumn("impByRoleAlias", "*"));
         sq.addSelectColumn(Column.getColumn("impRoleAlias", "*"));
         sq.addJoin(new Join("AaaRole", "AaaImpliedRole", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, "impByRoleAlias", "aaaimpliedrole", 2));
         sq.addJoin(new Join("AaaImpliedRole", "AaaRole", new String[]{"IMPLIEDROLE_ID"}, new String[]{"ROLE_ID"}, "aaaimpliedrole", "impRoleAlias", 2));
         sq.setCriteria(new Criteria(Column.getColumn("impByRoleAlias", "NAME"), roleList.toArray(), 8));
         DataObject dobj = null;

         try {
            dobj = BeanHelper.getCachedPersistenceBean().get(sq);
         } catch (Exception var7) {
            throw new DataAccessException("Exception occured while fetching dataobject", var7);
         }

         logger.log(Level.FINEST, "dataobject obtained for implied roles is : {0}", dobj);
         if (!dobj.isEmpty()) {
            List<String> roles = new ArrayList<>();
            Iterator itr = dobj.getRows("impRoleAlias");
            Row temp = null;

            while (itr.hasNext()) {
               temp = (Row)itr.next();
               roles.add((String)temp.get("NAME"));
            }

            impRoleList.addAll(roles);
            impRoleList.addAll(getImpliedRoles(roles));
         }

         return impRoleList;
      } else {
         return impRoleList;
      }
   }

   public static DataObject getAccountDOForSSOID(String ssoId, String serviceName) throws DataAccessException {
      logger.log(Level.FINEST, "fetching account dataobject for ssoid : {0} and service : {1}", new Object[]{ssoId, serviceName});
      DataObject accountDobj = null;
      Object accountID = sessionDetails.isEmpty() ? null : sessionDetails.get(ssoId).get(0);
      Criteria criteria = new Criteria(Column.getColumn("AaaService", "NAME"), serviceName, 0);
      criteria = criteria.or(new Criteria(Column.getColumn("AaaService", "NAME"), "System", 0));
      if (accountID == null) {
         criteria = criteria.and(new Criteria(Column.getColumn("AaaAccHttpSession", "SSO_ID"), ssoId, 0));
      } else {
         criteria = criteria.and(new Criteria(Column.getColumn("AaaAccount", "ACCOUNT_ID"), accountID, 0));
      }

      logger.log(Level.FINEST, "Criteri string = {0}", criteria);

      try {
         accountDobj = BeanHelper.getCachedPersistenceBean().getForPersonality(accountID == null ? "AccountDOForSSO" : "AccountDOForAccountID", criteria);
         logger.log(Level.FINEST, "account data object fetched for ssoid : {0} and service : {1} is : {2}", new Object[]{ssoId, serviceName, accountDobj});
         return accountDobj;
      } catch (Exception var6) {
         throw new DataAccessException("Exception occured while fetching account dataobject for ssoid ", var6);
      }
   }

   public static List getSessionIds(String ssoId) {
      if (!sessionDetails.isEmpty()) {
         return Arrays.asList(sessionDetails.get(ssoId).get(1));
      } else {
         List sessionIdList = new ArrayList();

         try {
            Criteria criteria = new Criteria(Column.getColumn("AaaAccHttpSession", "SSO_ID"), ssoId, 0);
            DataObject dobj = DataAccess.get("AaaAccHttpSession", criteria);
            Iterator itr = dobj.getRows("AaaAccHttpSession");
            Row row = null;

            while (itr.hasNext()) {
               row = (Row)itr.next();
               sessionIdList.add((Long)row.get("SESSION_ID"));
            }
         } catch (DataAccessException var6) {
            logger.log(Level.SEVERE, "DataAccessException caught while trying to get sessionIds for ssoId : ", (Throwable)var6);
         }

         return sessionIdList;
      }
   }

   public static DataObject getAccountDO(String loginName, String serviceName) throws DataAccessException {
      return getAccountDO(loginName, serviceName, null);
   }

   public static DataObject getAccountDO(String loginName, String serviceName, String domainName) throws DataAccessException {
      logger.log(Level.FINEST, "fetching account dataobject for loginname : {0}, service : {1}", new Object[]{"*****", serviceName});
      DataObject accountDobj = null;

      try {
         domainName = domainName != null && domainName.trim().length() != 0
            ? domainName
            : (String)MetaDataUtil.getTableDefinitionByName("AaaLogin").getColumnDefinitionByName("DOMAINNAME").getDefaultValue();
      } catch (MetaDataException var9) {
         logger.info("Exception occured while obtaining default of [AAALOGIN.DOMAINNAME]");
         var9.printStackTrace();
      }

      SelectQuery query = new SelectQueryImpl(Table.getTable("AaaLogin"));
      query.addSelectColumn(Column.getColumn(null, "*"));
      query.addJoin(new Join("AaaLogin", "AaaUser", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
      query.addJoin(new Join("AaaUser", "AaaUserStatus", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
      query.addJoin(new Join("AaaUser", "AaaUserProfile", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 1));
      query.addJoin(new Join("AaaLogin", "AaaAccount", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
      query.addJoin(new Join("AaaAccount", "AaaAccountStatus", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 1));
      query.addJoin(
         new Join(
            "AaaAccount",
            "AaaAccBadLoginStatus",
            new Criteria(Column.getColumn("AaaAccount", "ACCOUNT_ID"), Column.getColumn("AaaAccBadLoginStatus", "ACCOUNT_ID"), 0)
               .and(new Criteria(Column.getColumn("AaaAccBadLoginStatus", "NUMOF_BADLOGIN"), new Integer(0), 1)),
            1
         )
      );
      query.addJoin(new Join("AaaAccount", "AaaAccAdminProfile", new String[]{"ACCOUNTPROFILE_ID"}, new String[]{"ACCOUNTPROFILE_ID"}, 1));
      query.addJoin(new Join("AaaAccount", "AaaService", new String[]{"SERVICE_ID"}, new String[]{"SERVICE_ID"}, 2));
      query.addJoin(new Join("AaaAccount", "AaaAccPassword", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 1));
      query.addJoin(new Join("AaaAccPassword", "AaaPassword", new String[]{"PASSWORD_ID"}, new String[]{"PASSWORD_ID"}, 2));
      query.addJoin(new Join("AaaPassword", "AaaPasswordProfile", new String[]{"PASSWDPROFILE_ID"}, new String[]{"PASSWDPROFILE_ID"}, 1));
      query.addJoin(new Join("AaaPassword", "AaaPasswordStatus", new String[]{"PASSWORD_ID"}, new String[]{"PASSWORD_ID"}, 1));
      query.addJoin(new Join("AaaAccount", "AaaAuthorizedRole", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 1));
      query.addJoin(new Join("AaaAuthorizedRole", "AaaRole", new String[]{"ROLE_ID"}, new String[]{"ROLE_ID"}, 1));
      Criteria criteria = new Criteria(Column.getColumn("AaaService", "NAME"), serviceName, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("AaaLogin", "NAME"), loginName, 0, false));
      criteria = criteria.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
      query.setCriteria(criteria);

      try {
         accountDobj = DataAccess.get(query);
         if (accountDobj.getRow("AaaAccount") == null) {
            Criteria criteriaForSys = new Criteria(Column.getColumn("AaaService", "NAME"), "System", 0);
            criteriaForSys = criteriaForSys.and(new Criteria(Column.getColumn("AaaLogin", "NAME"), loginName, 0, false));
            criteriaForSys = criteriaForSys.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
            SelectQuery clonedQuery = (SelectQuery)query.clone();
            clonedQuery.setCriteria(criteriaForSys);
            accountDobj = DataAccess.get(clonedQuery);
         }

         return accountDobj;
      } catch (Exception var8) {
         logger.log(Level.FINEST, "Exception occured while fetching account dataobject", (Throwable)var8);
         throw new DataAccessException("Exception occured while fetching account dataobject", var8);
      }
   }

   public static DataObject getAccountPasswordDO(String loginName, String serviceName) throws DataAccessException {
      return getAccountPasswordDO(loginName, serviceName, null);
   }

   public static DataObject getAccountPasswordDO(String loginName, String serviceName, String domainName) throws DataAccessException {
      logger.log(Level.FINEST, "fetching account password dataobject for loginname : {0}, service : {1}", new Object[]{"*****", serviceName});
      DataObject accPassDO = null;

      try {
         domainName = domainName != null && domainName.trim().length() != 0
            ? domainName
            : (String)MetaDataUtil.getTableDefinitionByName("AaaLogin").getColumnDefinitionByName("DOMAINNAME").getDefaultValue();
      } catch (MetaDataException var9) {
         logger.info("Exception occured while obtaining default of [AAALOGIN.DOMAINNAME]");
         var9.printStackTrace();
      }

      SelectQuery query = new SelectQueryImpl(Table.getTable("AaaLogin"));
      query.addJoin(new Join("AaaLogin", "AaaAccount", new String[]{"LOGIN_ID"}, new String[]{"LOGIN_ID"}, 2));
      query.addJoin(new Join("AaaAccount", "AaaService", new String[]{"SERVICE_ID"}, new String[]{"SERVICE_ID"}, 2));
      query.addJoin(new Join("AaaAccount", "AaaAccPassword", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 2));
      query.addJoin(new Join("AaaAccPassword", "AaaPassword", new String[]{"PASSWORD_ID"}, new String[]{"PASSWORD_ID"}, "AaaAccPassword", "currentPass", 2));
      query.addJoin(
         new Join(
            "AaaPassword", "AaaPasswordProfile", new String[]{"PASSWDPROFILE_ID"}, new String[]{"PASSWDPROFILE_ID"}, "currentPass", "AaaPasswordProfile", 2
         )
      );
      query.addJoin(
         new Join("AaaPassword", "AaaPasswordStatus", new String[]{"PASSWORD_ID"}, new String[]{"PASSWORD_ID"}, "currentPass", "currentPassStatus", 2)
      );
      query.addJoin(
         new Join("AaaPassword", "AaaPasswordRule", new String[]{"PASSWDRULE_ID"}, new String[]{"PASSWDRULE_ID"}, "currentPass", "AaaPasswordRule", 2)
      );
      query.addJoin(new Join("AaaAccount", "AaaAccOldPassword", new String[]{"ACCOUNT_ID"}, new String[]{"ACCOUNT_ID"}, 1));
      query.addJoin(
         new Join("AaaAccOldPassword", "AaaPassword", new String[]{"OLDPASSWORD_ID"}, new String[]{"PASSWORD_ID"}, "AaaAccOldPassword", "oldPass", 1)
      );
      query.addJoin(new Join("AaaPassword", "AaaPasswordStatus", new String[]{"PASSWORD_ID"}, new String[]{"PASSWORD_ID"}, "oldPass", "oldPassStatus", 1));
      query.addSelectColumn(Column.getColumn("currentPass", "*"));
      query.addSelectColumn(Column.getColumn("currentPassStatus", "*"));
      query.addSelectColumn(Column.getColumn("AaaAccPassword", "*"));
      query.addSelectColumn(Column.getColumn("AaaAccOldPassword", "*"));
      query.addSelectColumn(Column.getColumn("AaaPasswordProfile", "*"));
      query.addSelectColumn(Column.getColumn("AaaPasswordRule", "*"));
      query.addSelectColumn(Column.getColumn("oldPass", "*"));
      query.addSelectColumn(Column.getColumn("oldPassStatus", "*"));
      Criteria criteria = new Criteria(Column.getColumn("AaaService", "NAME"), serviceName, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("AaaLogin", "NAME"), loginName, 0, false));
      criteria = criteria.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
      query.setCriteria(criteria);

      try {
         accPassDO = DataAccess.get(query);
         if (!accPassDO.containsTable("currentPass")) {
            Criteria criteriaForSys = new Criteria(Column.getColumn("AaaService", "NAME"), "System", 0);
            criteriaForSys = criteriaForSys.and(new Criteria(Column.getColumn("AaaLogin", "NAME"), loginName, 0, false));
            criteriaForSys = criteriaForSys.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false));
            SelectQuery clonedQuery = (SelectQuery)query.clone();
            clonedQuery.setCriteria(criteriaForSys);
            accPassDO = DataAccess.get(clonedQuery);
         }

         return accPassDO;
      } catch (Exception var8) {
         throw new DataAccessException("Exception occured when fetching account password dataobject", var8);
      }
   }

   public static Object getBeanInstance(String beanName) {
      Object instance = null;

      try {
         instance = BeanUtil.lookup(beanName);
      } catch (Exception var3) {
         logger.log(Level.SEVERE, "Exception caught while looking up Bean : {0}  : {1}", new Object[]{beanName, var3});
      }

      return instance;
   }

   public static Persistence getPersistence(String beanName) {
      return (Persistence)getBeanInstance(beanName);
   }

   public static ReadOnlyPersistence getCachedPersistence(String beanName) {
      return (ReadOnlyPersistence)getBeanInstance(beanName);
   }

   public static Object getObject(String tablename, String getColName, String gvnColName, Object value) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn(tablename, gvnColName), value, 0);
      DataObject dobj = null;

      try {
         dobj = BeanHelper.getCachedPersistenceBean().get(tablename, criteria);
      } catch (Exception var7) {
         throw new DataAccessException("Exception occured while fetching dataobject", var7);
      }

      return dobj.getFirstValue(tablename, getColName);
   }

   public static Row getRowMatching(String tablename, String colName, Object value) throws DataAccessException {
      Criteria criteria = new Criteria(Column.getColumn(tablename, colName), value, 0);
      DataObject dobj = null;

      try {
         dobj = BeanHelper.getCachedPersistenceBean().get(tablename, criteria);
      } catch (Exception var6) {
         throw new DataAccessException("Exception occured while fetching dataobject", var6);
      }

      return dobj.getFirstRow(tablename);
   }

   public static DataObject updateAuthConf(DataObject authConfDO) throws Exception {
      try {
         logger.log(Level.INFO, "account conf DO obtained is : {0}", authConfDO);
         if (authConfDO.getRow("AaaUser") != null && authConfDO.getRow("AaaAccount") != null) {
            authConfDO = fillUserStatus(authConfDO);
            authConfDO = fillTimeStamp(authConfDO);
            authConfDO = fillAccountStatus(authConfDO, true);
            authConfDO = fillPasswordStatus(authConfDO, true);
         }

         logger.log(Level.INFO, "authconf DO to be populated is : {0}", authConfDO);
         return DataAccess.update(authConfDO);
      } catch (DataAccessException var2) {
         logger.log(Level.SEVERE, "DataAccessException caught while trying to populate authconf : {0}", authConfDO);
         logger.log(Level.SEVERE, "Exception  : {0}", (Throwable)var2);
         throw new RuntimeException("DataAccessException occured while populating authconf dataobject", var2);
      }
   }

   public static DataObject populateAuthConf(URL url, Row confToModuleRow) throws Exception {
      try {
         DataObject authConfDO = Xml2DoConverter.transform(url);
         logger.log(Level.FINEST, "account conf DO obtained from xml is : {0}", authConfDO);
         authConfDO = fillUserStatus(authConfDO);
         authConfDO = fillTimeStamp(authConfDO);
         authConfDO = fillAccountStatus(authConfDO);
         authConfDO = fillPasswordStatus(authConfDO);
         if (confToModuleRow != null) {
            Row row = authConfDO.getRow("ConfFile");
            if (row != null) {
               Object fileID = row.get("FILEID");
               confToModuleRow.set(1, fileID);
               authConfDO.addRow(confToModuleRow);
            }
         }

         logger.log(Level.FINEST, "authconf DO to be populated is : {0}", authConfDO);
         return DataAccess.add(authConfDO);
      } catch (DataAccessException var5) {
         logger.log(Level.SEVERE, "DataAccessException caught while trying to populate authconf url : {0}", url);
         logger.log(Level.SEVERE, "Exception  : {0}", (Throwable)var5);
         throw new RuntimeException("DataAccessException occured while populating authconf dataobject", var5);
      }
   }

   public static DataObject populateAuthConf(DataObject authConfDO) throws Exception {
      try {
         logger.log(Level.FINEST, "account conf DO obtained is : {0}", authConfDO);
         authConfDO = fillUserStatus(authConfDO);
         authConfDO = fillTimeStamp(authConfDO);
         authConfDO = fillAccountStatus(authConfDO);
         authConfDO = fillPasswordStatus(authConfDO);
         logger.log(Level.FINEST, "authconf DO to be populated is : {0}", authConfDO);
         return DataAccess.add(authConfDO);
      } catch (DataAccessException var2) {
         logger.log(Level.SEVERE, "DataAccessException caught while trying to populate authconf : {0}", authConfDO);
         logger.log(Level.SEVERE, "Exception  : {0}", (Throwable)var2);
         throw new RuntimeException("DataAccessException occured while populating authconf dataobject", var2);
      }
   }

   private static DataObject fillTimeStamp(DataObject dobj) throws Exception {
      logger.log(Level.FINEST, "fileTimeStamp called with DO : {0}", dobj);
      Row temp = null;
      Long now = new Long(System.currentTimeMillis());
      Iterator orgIterator = dobj.getRows("AaaOrganization");
      if (orgIterator != null) {
         while (orgIterator.hasNext()) {
            temp = (Row)orgIterator.next();
            temp.set("CREATEDTIME", now);
            dobj.updateRow(temp);
         }
      }

      Iterator userIterator = dobj.getRows("AaaUser");
      if (userIterator != null) {
         while (userIterator.hasNext()) {
            temp = (Row)userIterator.next();
            temp.set("CREATEDTIME", now);
            dobj.updateRow(temp);
         }
      }

      Iterator accountIterator = dobj.getRows("AaaAccount");
      if (accountIterator != null) {
         while (accountIterator.hasNext()) {
            temp = (Row)accountIterator.next();
            temp.set("CREATEDTIME", now);
            dobj.updateRow(temp);
         }
      }

      Iterator passwdIterator = dobj.getRows("AaaPassword");
      if (passwdIterator != null) {
         while (passwdIterator.hasNext()) {
            temp = (Row)passwdIterator.next();
            temp.set("CREATEDTIME", now);
            dobj.updateRow(temp);
         }
      }

      logger.log(Level.FINEST, "updated the auth-conf data object with timestamp : {0}", dobj);
      return dobj;
   }

   private static DataObject fillUserStatus(DataObject dobj) throws Exception {
      Iterator userItr = dobj.getRows("AaaUser");

      while (userItr.hasNext()) {
         Row userRow = (Row)userItr.next();
         Row userStatusRow = new Row("AaaUserStatus");
         userStatusRow.set("USER_ID", userRow.get("USER_ID"));
         userStatusRow.set("STATUS", "ACTIVE");
         userStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
         Row xmlRow = dobj.getRow("AaaUserStatus", userStatusRow);
         if (xmlRow == null) {
            dobj.addRow(userStatusRow);
         } else {
            int[] indices = xmlRow.getChangedColumnIndex();

            for (int index = 0; index < indices.length; index++) {
               userStatusRow.set(indices[index], xmlRow.get(indices[index]));
            }

            dobj.updateRow(userStatusRow);
         }
      }

      logger.log(Level.FINEST, "dataobject after filling user status : {0}", dobj);
      return dobj;
   }

   private static DataObject fillAccountStatus(DataObject dobj) throws Exception {
      return fillAccountStatus(dobj, false);
   }

   private static DataObject fillAccountStatus(DataObject dobj, boolean fetchFromDB) throws Exception {
      Iterator accounts = dobj.getRows("AaaAccount");
      Row profileRow = null;
      Row accRow = null;
      long createtime = 0L;
      int validityPeriod = 0;
      long expat = 0L;
      long multiplyF = 86400000L;
      logger.log(Level.FINEST, " muliply factor = {0}", new Long(multiplyF));

      while (accounts.hasNext()) {
         accRow = (Row)accounts.next();
         createtime = (Long)accRow.get("CREATEDTIME");
         logger.log(Level.FINEST, "creatime time : {0}", new Long(createtime));
         Row accAdminProfileRow = new Row("AaaAccAdminProfile");
         accAdminProfileRow.set("ACCOUNTPROFILE_ID", accRow.get("ACCOUNTPROFILE_ID"));
         profileRow = dobj.getRow("AaaAccAdminProfile", accAdminProfileRow);
         if (profileRow == null) {
            if (fetchFromDB) {
               Long accAdminProfileId = (Long)accRow.get(4);
               DataObject accAdminProfileDO = DataAccess.get(
                  "AaaAccAdminProfile", new Criteria(new Column("AaaAccAdminProfile", "ACCOUNTPROFILE_ID"), accAdminProfileId, 0)
               );
               profileRow = accAdminProfileDO.getRow("AaaAccAdminProfile");
            }

            if (profileRow == null) {
               throw new Exception("AaaAccAdminProfile row not found in the dataobject" + dobj);
            }
         }

         validityPeriod = (Integer)profileRow.get("EXP_AFTER");
         logger.log(Level.FINEST, "validity period = {0}", new Integer(validityPeriod));
         if (validityPeriod == -1) {
            expat = -1L;
         } else {
            expat = createtime + validityPeriod * multiplyF;
         }

         Row accStatusRow = new Row("AaaAccountStatus");
         accStatusRow.set("ACCOUNT_ID", accRow.get("ACCOUNT_ID"));
         accStatusRow.set("EXPIREAT", new Long(expat));
         accStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
         accStatusRow.set("STATUS", "NEW");
         dobj.addRow(accStatusRow);
      }

      logger.log(Level.FINEST, "account dataobject after filling AaaAccountStatus is : {0}", dobj);
      return dobj;
   }

   private static DataObject fillPasswordStatus(DataObject dobj) throws Exception {
      return fillPasswordStatus(dobj, false);
   }

   private static DataObject fillPasswordStatus(DataObject dobj, boolean fetchFromDB) throws Exception {
      Iterator passwords = dobj.getRows("AaaPassword");
      Row profileRow = null;
      Row passRow = null;
      long createtime = 0L;
      int validityPeriod = 0;
      long expat = 0L;
      long multiplyF = 86400000L;

      while (passwords.hasNext()) {
         passRow = (Row)passwords.next();
         createtime = (Long)passRow.get("CREATEDTIME");
         logger.log(Level.FINEST, "creatime time of password : {0}", new Long(createtime));
         Row passProfileRow_pk = new Row("AaaPasswordProfile");
         passProfileRow_pk.set("PASSWDPROFILE_ID", passRow.get("PASSWDPROFILE_ID"));
         profileRow = dobj.getRow("AaaPasswordProfile", passProfileRow_pk);
         if (profileRow == null) {
            if (fetchFromDB) {
               DataObject passwordProfileDO = DataAccess.get(
                  "AaaPasswordProfile", new Criteria(new Column("AaaPasswordProfile", "PASSWDPROFILE_ID"), passRow.get(5), 0)
               );
               profileRow = passwordProfileDO.getRow("AaaPasswordProfile");
            }

            if (profileRow == null) {
               throw new Exception("No row found for AaaPasswordProfile in the dataobject " + dobj);
            }
         }

         validityPeriod = (Integer)profileRow.get("EXP_AFTER");
         logger.log(Level.FINEST, "validity period of password = {0}", new Integer(validityPeriod));
         if (validityPeriod == -1) {
            expat = -1L;
         } else {
            expat = createtime + validityPeriod * multiplyF;
         }

         Row passStatusRow = new Row("AaaPasswordStatus");
         passStatusRow.set("PASSWORD_ID", passRow.get("PASSWORD_ID"));
         passStatusRow.set("EXPIREAT", new Long(expat));
         passStatusRow.set("STATUS", "NEW");
         passStatusRow.set("UPDATEDTIME", new Long(System.currentTimeMillis()));
         dobj.addRow(passStatusRow);
      }

      logger.log(Level.FINEST, "account dataobject after filling AaaPasswordStatus is : {0}", dobj);
      return dobj;
   }

   public static List getAccountList() {
      List accountList = new ArrayList();

      try {
         Criteria crit = null;
         DataObject dobj = BeanHelper.getCachedPersistenceBean().get("AaaAccount", crit);
         if (!dobj.isEmpty()) {
            Iterator itr = dobj.getRows("AaaAccount");
            Row temp = null;

            while (itr.hasNext()) {
               temp = (Row)itr.next();
               accountList.add(temp.get("ACCOUNT_ID"));
            }
         }
      } catch (DataAccessException var5) {
         logger.log(Level.WARNING, "unable to fetch the account for service : ", (Throwable)var5);
      }

      return accountList;
   }

   public static List getAuthorizedRolesList(Long accountId) throws DataAccessException {
      List roleList = getAuthRolesList(accountId);
      List impliedRoles = getImpliedRoles(roleList);
      roleList.addAll(impliedRoles);
      return roleList;
   }

   private static List getAuthRolesList(Long accountId) throws DataAccessException {
      List roleList = new ArrayList();

      try {
         DataObject dobj = BeanHelper.getCachedPersistenceBean()
            .get("AaaAuthorizedRole", new Criteria(Column.getColumn("AaaAuthorizedRole", "ACCOUNT_ID"), accountId, 0));
         if (!dobj.isEmpty()) {
            Iterator itr = dobj.getRows("AaaAuthorizedRole");
            Row temp = null;

            while (itr.hasNext()) {
               temp = (Row)itr.next();
               Long roleId = (Long)temp.get("ROLE_ID");
               String roleName = (String)getObject("AaaRole", "NAME", "ROLE_ID", roleId);
               roleList.add(roleName);
            }

            logger.log(Level.FINEST, "authorized roles : {0}", roleList);
         } else {
            logger.log(Level.FINEST, "accountid does not have a corresponding role");
         }
      } catch (DataAccessException var7) {
         logger.log(Level.WARNING, "unable to fetch roles from the account dataobject : ", (Throwable)var7);
      }

      return roleList;
   }

   public static void addAccountDO(String loginName, String domain, String defaultRole) throws DataAccessException, PasswordException {
      addAccountDO(loginName, domain, "System", defaultRole);
   }

   public static void addAccountDO(String loginName, String domain, String service, String defaultRole) throws DataAccessException, PasswordException {
      try {
         domain = domain != null && domain.trim().length() != 0
            ? domain
            : (String)MetaDataUtil.getTableDefinitionByName("AaaLogin").getColumnDefinitionByName("DOMAINNAME").getDefaultValue();
      } catch (MetaDataException var12) {
         logger.info("Exception occured while obtaining default of [AAALOGIN.DOMAINNAME]");
         var12.printStackTrace();
      }

      WritableDataObject dobj = new WritableDataObject();
      Row userRow = new Row("AaaUser");
      userRow.set(2, loginName);
      dobj.addRow(userRow);
      Row loginRow = new Row("AaaLogin");
      loginRow.set(3, loginName);
      loginRow.set(2, userRow.get(1));
      loginRow.set("DOMAINNAME", domain);
      dobj.addRow(loginRow);
      Row accRow = new Row("AaaAccount");
      accRow.set(3, AuthUtil.getServiceId(service));
      accRow.set(4, AuthUtil.getAccountProfileId("Profile 1"));
      accRow.set(2, loginRow.get("LOGIN_ID"));
      Row passwordRow = new Row("AaaPassword");
      passwordRow.set("PASSWORD", "NOPASSWD");
      passwordRow.set("PASSWDPROFILE_ID", AuthUtil.getPasswordProfileId("Profile 1"));
      dobj.addRow(passwordRow);
      Row accPassRow = new Row("AaaAccPassword");
      accPassRow.set("ACCOUNT_ID", accRow.get("ACCOUNT_ID"));
      accPassRow.set("PASSWORD_ID", passwordRow.get("PASSWORD_ID"));
      dobj.addRow(accPassRow);
      if (defaultRole != null) {
         Row accAuthRow = new Row("AaaAuthorizedRole");
         accAuthRow.set("ACCOUNT_ID", accRow.get("ACCOUNT_ID"));
         accAuthRow.set("ROLE_ID", AuthUtil.getRoleId(defaultRole));
         dobj.addRow(accAuthRow);
      }

      dobj.addRow(accRow);
      int noOfSubAccounts = -1;
      Row accOwnerProfileRow = new Row("AaaAccOwnerProfile");
      accOwnerProfileRow.set("ACCOUNT_ID", accRow.get("ACCOUNT_ID"));
      accOwnerProfileRow.set("ALLOWED_SUBACCOUNT", new Integer(noOfSubAccounts));
      dobj.addRow(accOwnerProfileRow);
      AuthUtil.createUserAccount(dobj);
   }

   public static void removeOldLoginAuditData(int days) throws DataAccessException {
      Criteria c = new Criteria(Column.getColumn("AaaAccSession", "CLOSETIME"), new Long(System.currentTimeMillis() - days * 86400000), 7);
      c = c.and(new Criteria(Column.getColumn("AaaAccSession", "CLOSETIME"), 0, 1));
      BeanHelper.getPurePersistenceBean().delete(c);
   }
}
