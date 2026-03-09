package com.manageengine.adssp.server.selfservice.passwordsync;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.ADHandler;
import com.adventnet.sym.adsm.common.server.DCConfiguration.DCConfigUtil;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.db.util.DBUtil;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.NativeException;
import com.manageengine.adssp.server.util.HashUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONObject;

public class PasswordSyncUtil {
   private static Logger logger = Logger.getLogger(PasswordSyncUtil.class.getName());
   public static final String SYNC_DETAILS_TABLE = "SSPPasswordSyncDetails";
   public static final String USER_NAME = "USER_NAME";
   public static final String DOMAIN_NAME = "DOMAIN_NAME";
   public static final String PASSWORD_LAST_SET = "PASSWORD_LAST_SET";
   public static final String SALT = "SALT";
   public static final String MODULE = "PASSWORD_SYNC";
   public static final String DC_DETAILS_TABLE = "ADSMDCConfiguration";
   public static final String DOMAIN_CONTROLLER_NAME = "DOMAIN_CONTROLLER_NAME";

   public static void updatePasswordSyncInfo(Hashtable userDetails, String password, ArrayList singleDCList) {
      try {
         String userDomain = (String)userDetails.get("DOMAIN_NAME");
         String userName = (String)userDetails.get("USER_NAME");
         String pwdLastSet = getPwdLastSet(userName, userDomain, singleDCList);
         logger.log(Level.INFO, "Updating password last set into DB as - " + pwdLastSet);
         Hashtable<String, String> pwdDetails = new Hashtable<>();
         pwdDetails.put("PASSWORD_LAST_SET", pwdLastSet);
         updatePasswordSyncInfo(userName, userDomain, pwdLastSet, password);
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception while updating password details in DB.", (Throwable)var7);
      }
   }

   public static String getPwdLastSet(String samAccountName, String domainName, ArrayList singleDCList) {
      String pwdLastSetString = "0";

      try {
         String pwdLastSetAttribute = "pwdLastSet";
         ArrayList attributeList = new ArrayList();
         attributeList.add(pwdLastSetAttribute);
         Properties domainProperties = DomainHandler.getConfiguredValues(domainName, 1L);
         domainProperties.put("DOMAIN_CONTROLLER_LIST", singleDCList);
         logger.log(Level.INFO, "In getPwdLastSet. Dc to be fetched from is " + singleDCList);
         String searchString = "(&(objectClass=user)(objectCategory=person)(samAccountName=" + StringUtil.ldapEscape(samAccountName) + "))";
         ArrayList list = ADHandler.getObjectsWithOutListener(
            domainProperties, domainProperties.getProperty("DEFAULT_NAMING_CONTEXT"), attributeList, searchString
         );
         if (list.size() > 0) {
            Properties properties = (Properties)list.get(0);
            ArrayList valueList = (ArrayList)properties.get(pwdLastSetAttribute);
            if (valueList != null && valueList.size() > 0) {
               pwdLastSetString = (String)valueList.get(0);
            }
         }
      } catch (Exception var11) {
         logger.log(Level.SEVERE, "Exception while getting pwdLastSet", (Throwable)var11);
      }

      logger.log(Level.INFO, "in getPwdLastSet return value is " + pwdLastSetString);
      return pwdLastSetString;
   }

   public static String getPwdLastSet(String samAccountName, String domainName, String dcMachineName) {
      String pwdLastSetString = "0";

      try {
         ArrayList dcList = new ArrayList();
         dcList.add(dcMachineName);
         pwdLastSetString = getPwdLastSet(samAccountName, domainName, dcList);
      } catch (Exception var5) {
         logger.log(Level.SEVERE, "Exception while getting pwdLastSet", (Throwable)var5);
      }

      return pwdLastSetString;
   }

   public static void updatePasswordSyncInfo(String userName, String domainName, String pwdLastSet, String password) throws Exception {
      Criteria criteria = new Criteria(Column.getColumn("SSPPasswordSyncDetails", "USER_NAME"), userName, 0);
      criteria = criteria.and(new Criteria(Column.getColumn("SSPPasswordSyncDetails", "DOMAIN_NAME"), domainName, 0));
      DataObject dataObject = DBUtil.getDataObject("SSPPasswordSyncDetails", criteria);
      boolean isUpdate = false;
      Row row = null;
      Long hashTime = System.currentTimeMillis();
      if (!dataObject.isEmpty()) {
         isUpdate = true;
         row = dataObject.getFirstRow("SSPPasswordSyncDetails");
      } else {
         row = new Row("SSPPasswordSyncDetails");
         row.set("USER_NAME", userName);
         row.set("DOMAIN_NAME", domainName);
      }

      String salt = (String)row.get("SALT");
      if (StringUtil.isEmpty(salt)) {
         salt = HashUtil.generateSalt("bcrypt");
         row.set("SALT", salt);
      }

      String passwordHash = HashUtil.getHashValue(password, salt, "bcrypt");
      Object bufferId = row.get("BUFFER_ID");
      if (isUpdate && bufferId != null) {
         bufferId = PasswordBufferManager.addOrUpdatePasswordInBuffer((Long)bufferId, passwordHash, "PASSWORD_SYNC");
      } else {
         bufferId = PasswordBufferManager.addOrUpdatePasswordInBuffer(null, passwordHash, "PASSWORD_SYNC");
      }

      row.set("BUFFER_ID", bufferId);
      row.set("PASSWORD_LAST_SET", Long.valueOf(pwdLastSet));
      if (isUpdate) {
         dataObject.updateRow(row);
         CommonUtil.getPersistence(new boolean[0]).update(dataObject);
      } else {
         dataObject.addRow(row);
         CommonUtil.getPersistence(new boolean[0]).add(dataObject);
      }
   }

   public static JSONObject getPasswordSyncDetails(String userName, String domainName) {
      try {
         Criteria criteria = new Criteria(Column.getColumn("SSPPasswordSyncDetails", "USER_NAME"), userName, 0);
         criteria = criteria.and(new Criteria(Column.getColumn("SSPPasswordSyncDetails", "DOMAIN_NAME"), domainName, 0));
         criteria = criteria.and(new Criteria(Column.getColumn("SSPTmpPasswordBuffer", "PASSWORD_HASH_EXPIRY_TIME"), System.currentTimeMillis(), 5));
         List<String> tables = new ArrayList<>();
         tables.add("SSPTmpPasswordBuffer");
         tables.add("SSPPasswordSyncDetails");
         DataObject dataObject = DBUtil.getPersistence().get(tables, criteria);
         if (dataObject.size("SSPPasswordSyncDetails") > 0) {
            Row row = dataObject.getFirstRow("SSPPasswordSyncDetails");
            JSONObject passwordSyncDetails = DBUtil.getAsJSON(row);
            if (dataObject.size("SSPTmpPasswordBuffer") > 0) {
               Row row1 = dataObject.getFirstRow("SSPTmpPasswordBuffer");
               passwordSyncDetails.put("PASSWORD_HASH", row1.get("PASSWORD_HASH"));
               passwordSyncDetails.put("PASSWORD_HASH_TIME", row1.get("PASSWORD_HASH_TIME"));
               passwordSyncDetails.put("PASSWORD_HASH_EXPIRY_TIME", row1.get("PASSWORD_HASH_EXPIRY_TIME"));
               passwordSyncDetails.put("MODULE", row1.get("MODULE"));
               passwordSyncDetails.put("BUFFER_ID", row1.get("BUFFER_ID"));
            }

            return passwordSyncDetails;
         }
      } catch (Exception var8) {
         logger.log(Level.SEVERE, "Exception in getting Password Sync Info from database", (Throwable)var8);
      }

      return new JSONObject();
   }

   public static boolean comparePwdLastSet(
      String userName, String domainName, String pwdLastSetAD, String password, boolean updateInDB, boolean isCompareTargetADPwdLastSet
   ) {
      boolean retValue = false;

      try {
         JSONObject pwdSyncInfo = getPasswordSyncDetails(userName, domainName);
         Long pwdLastSetinDB = pwdSyncInfo.optLong("PASSWORD_LAST_SET", 0L);
         Long pwdLastSetinAD = Long.parseLong(pwdLastSetAD);
         logger.log(
            Level.INFO,
            "username  : " + StringUtil.getPartialUserName(userName) + " pwdLastSetinAD : " + pwdLastSetinAD + " pwdLastSetinDB : " + pwdLastSetinDB
         );
         int diffInt = pwdLastSetinAD.compareTo(pwdLastSetinDB);
         if (diffInt > 0 || (pwdLastSetinAD == 0L || diffInt == 0 && isCompareTargetADPwdLastSet) && !isSamePassword(pwdSyncInfo, password)) {
            logger.log(Level.INFO, "Updating PASSWORD_LAST_SET attribute from comparePwdLastSet method");
            if (updateInDB) {
               updatePasswordSyncInfo(userName, domainName, pwdLastSetAD, password);
            }

            retValue = true;
         }
      } catch (Exception var14) {
         logger.log(Level.SEVERE, var14 + " occured in comparePwdLastSet");
      } finally {
         logger.log(Level.INFO, "comparePwdLastSet return value is " + retValue);
      }

      return retValue;
   }

   public static boolean comparePwdLastSet(String userName, String domainName, String pwdLastSetAD, String password) {
      return comparePwdLastSet(userName, domainName, pwdLastSetAD, password, true, false);
   }

   public static String getMaxPwdLastSet(Hashtable userDetails, String updateInAllDCs) {
      logger.log(Level.INFO, "In getMaxPwdLastSet");
      String maxPwdLastSetString = "0";

      try {
         String pwdLastSetAttribute = "pwdLastSet";
         ArrayList attributeList = new ArrayList();
         attributeList.add(pwdLastSetAttribute);
         Properties domainProperties = DomainHandler.getConfiguredValues((String)userDetails.get("DOMAIN_NAME"), new Long(1L));
         ArrayList dcList = (ArrayList)domainProperties.get("DOMAIN_CONTROLLER_LIST");
         JSONArray dcsToBeUpdated = DCConfigUtil.getDCsToBeUpdated(dcList, userDetails, updateInAllDCs);
         logger.log(Level.INFO, "Domain controllers to get maxPwdLastSet from - " + dcsToBeUpdated.toString());
         String searchQuery = "(&(objectClass=user)(objectCategory=person)(samAccountName="
            + StringUtil.ldapEscape((String)userDetails.get("USER_NAME"))
            + "))";

         for (Object object : dcsToBeUpdated) {
            ArrayList dcsList = new ArrayList();
            dcsList.add(object);
            domainProperties.put("DOMAIN_CONTROLLER_LIST", dcList);

            try {
               ArrayList list = ADHandler.getObjectsWithOutListener(
                  domainProperties, domainProperties.getProperty("DEFAULT_NAMING_CONTEXT"), attributeList, searchQuery
               );
               if (list.size() > 0) {
                  Properties properties = (Properties)list.get(0);
                  ArrayList valueList = (ArrayList)properties.get(pwdLastSetAttribute);
                  if (valueList != null && valueList.size() > 0) {
                     String pwdLastSetString = (String)valueList.get(0);
                     logger.log(Level.INFO, "pwdLastSet from DC {0} is {2}", new Object[]{object, pwdLastSetString});
                     Long maxPwdLastSet = Long.parseLong(maxPwdLastSetString);
                     Long currentPwdLastSet = Long.parseLong(pwdLastSetString);
                     int n = currentPwdLastSet.compareTo(maxPwdLastSet);
                     if (n > 0) {
                        maxPwdLastSetString = pwdLastSetString;
                     }
                  }
               }
            } catch (NativeException var19) {
               logger.log(Level.SEVERE, "Exception while getting pwdLastSet", (Throwable)var19);
            }
         }
      } catch (Exception var20) {
         logger.log(Level.SEVERE, "Exception while getting maxPwdLastSet", (Throwable)var20);
      }

      logger.log(Level.INFO, "getMaxPwdLastSet return value is {0}", maxPwdLastSetString);
      return maxPwdLastSetString;
   }

   public static boolean isSamePassword(JSONObject pwdSyncDetails, String password) {
      String passwordHash = pwdSyncDetails.optString("PASSWORD_HASH");
      boolean result = !StringUtil.isEmpty(passwordHash) && passwordHash.equals(HashUtil.getHashValue(password, pwdSyncDetails.getString("SALT"), "bcrypt"));
      logger.log(Level.INFO, "isSamePassword - : " + result);
      return result;
   }

   public static String getDomainControllerName(String machineName, String domainName) {
      try {
         String domainDnsName = DomainHandler.getDomainDNSName(domainName);
         StringBuilder machineNameFQDN = new StringBuilder(machineName).append(".").append(domainDnsName);
         Criteria criteria = new Criteria(Column.getColumn("ADSMDCConfiguration", "DOMAIN_CONTROLLER_NAME"), machineName, 0);
         criteria = criteria.or(new Criteria(Column.getColumn("ADSMDCConfiguration", "DOMAIN_CONTROLLER_NAME"), machineNameFQDN, 0));
         criteria = criteria.and(new Criteria(Column.getColumn("ADSMDCConfiguration", "DOMAIN_NAME"), domainDnsName, 0));
         DataObject dcObject = DBUtil.getCachedPersistence().get("ADSMDCConfiguration", criteria);
         if (!dcObject.isEmpty()) {
            Row dcRow = dcObject.getFirstRow("ADSMDCConfiguration");
            machineName = (String)dcRow.get("DOMAIN_CONTROLLER_NAME");
         }
      } catch (Exception var7) {
         logger.log(Level.SEVERE, "Exception while getting getDomainControllerName", (Throwable)var7);
      }

      return machineName;
   }

   public static boolean isSameTempPassword(Long loginId, String password) {
      Properties userProps = UserUtil.getUserTempPwd(loginId);
      String tempPassword = userProps.getProperty("TEMP_PWD");
      return password.equals(tempPassword);
   }
}
