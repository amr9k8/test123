package com.adventnet.sym.adsm.common.server.configuration;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.QueryConstructor;
import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.util.CommonUtil;
import com.manageengine.adssp.server.configuration.mfa.MFAConfigurationHandler;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class APCModuleHandler {
   public static final String SSPPCPOLICYVSMODULES = "SSPPCPOLICYVSMODULES";
   public static final String SSPPCMODULEFLAGS = "SSPPCMODULEFLAGS";
   public static final String SSPPCMODULES = "SSPPCMODULES";
   public static final String FLAG_BIT_VAL = "FLAG_BIT_VAL";
   public static final String FLAG_NAME = "FLAG_NAME";
   public static final String PC_MODULE_ID = "PC_MODULE_ID";
   public static final String PC_MODULE_NAME = "PC_MODULE_NAME";
   public static final String POLICY_ID = "POLICY_ID";
   public static final String FLAG_BIT_VALS = "FLAG_BIT_VALS";
   public static final String IS_ENABLED = "IS_ENABLED";
   public static final String VERIFICATION_CODE = "VERIFICATION_CODE";
   public static final String ENROLLMENT = "ENROLLMENT";
   public static final String ID_VERIFICATIONS = "ID_VERIFICATIONS";

   public static JSONObject getAPCValues(HttpServletRequest request) {
      JSONObject APCValues = new JSONObject();
      Long policyId = Long.parseLong(request.getParameter("policyId"));
      JSONArray allModuleIds = getAllModuleIds(policyId);

      try {
         for (int i = 0; i < allModuleIds.length(); i++) {
            JSONObject module = allModuleIds.getJSONObject(i);
            Long moduleId = module.getLong("PC_MODULE_ID");
            JSONArray flagNames = getModuleFlagNames(moduleId, policyId);
            Long bitValue = getModuleBitValue(moduleId, policyId);

            for (int j = 0; j < flagNames.length(); j++) {
               JSONObject flag = flagNames.getJSONObject(j);
               String flagName = flag.optString("FLAG_NAME", null);
               Long flagBitVal = flag.getLong("FLAG_BIT_VAL");
               Long flagPos = getFlagPos(flagBitVal);
               APCValues.put(flagName, getBitValue(flagPos, bitValue));
            }
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }

      return APCValues;
   }

   public static String getBitValue(long flagPos, long bitValue) {
      return (bitValue >> (int)flagPos & 1L) == 0L ? "0" : "1";
   }

   public static void setModuleValues(HttpServletRequest request, String moduleName) {
      try {
         Long policyId = Long.parseLong(request.getParameter("policyId"));
         Long moduleId = getModuleId(moduleName);
         Long bitVal = 0L;
         JSONArray flagNames = getModuleFlagNames(moduleId, policyId);
         Long prevValue = getModuleBitValue(moduleId, policyId);

         for (int j = 0; j < flagNames.length(); j++) {
            JSONObject flag = flagNames.getJSONObject(j);
            String flagName = flag.optString("FLAG_NAME", null);
            Long flagBitVal = flag.getLong("FLAG_BIT_VAL");
            Long flagPos = getFlagPos(flagBitVal);
            String flagVal = request.getParameter(flagName) != null
               ? (!request.getParameter(flagName).equals("0") ? "1" : "0")
               : getBitValue(flagPos, prevValue);
            if (flagVal.equals("1")) {
               bitVal = bitVal | 1 << (int)flagPos.longValue();
            }
         }

         setModule(moduleId, policyId, bitVal);
      } catch (Exception var13) {
         var13.printStackTrace();
      }
   }

   public static void setAPCValues(HttpServletRequest request) {
      Long policyId = Long.parseLong(request.getParameter("policyId"));
      JSONArray allModuleIds = getAllModuleIds(policyId);

      try {
         for (int i = 0; i < allModuleIds.length(); i++) {
            JSONObject module = allModuleIds.getJSONObject(i);
            Long moduleId = module.getLong("PC_MODULE_ID");
            Long bitVal = 0L;
            JSONArray flagNames = getModuleFlagNames(moduleId, policyId);

            for (int j = 0; j < flagNames.length(); j++) {
               JSONObject flag = flagNames.getJSONObject(j);
               String flagName = flag.optString("FLAG_NAME", null);
               Long flagBitVal = flag.getLong("FLAG_BIT_VAL");
               Long flagPos = getFlagPos(flagBitVal);
               if (request.getParameter(flagName).equals("1")) {
                  bitVal = bitVal | 1 << (int)flagPos.longValue();
               }
            }

            setModule(moduleId, policyId, bitVal);
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }
   }

   private static boolean isPowerOfTwo(long number) {
      if (number == 0L) {
         return true;
      } else if ((number & -number) == number) {
         return true;
      } else {
         return number < 0L ? false : false;
      }
   }

   public static long getFlagPos(long flagBitVal) {
      return isPowerOfTwo(flagBitVal) ? Long.toBinaryString(flagBitVal).length() - 1 : 0L;
   }

   public static JSONArray getAllModuleIds(Long policyId) {
      JSONArray flagList = new JSONArray();

      try {
         Criteria c = new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "POLICY_ID"), policyId, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("SSPPCPOLICYVSMODULES", c);
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows("SSPPCPOLICYVSMODULES");

            while (it.hasNext()) {
               JSONObject flag = new JSONObject();
               Row r = (Row)it.next();
               flag.put("PC_MODULE_ID", r.get("PC_MODULE_ID"));
               flagList.put(flag);
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return flagList;
   }

   public static JSONArray getModuleFlagNames(Long moduleId) {
      JSONArray flagList = new JSONArray();

      try {
         Criteria c = new Criteria(Column.getColumn("SSPPCMODULEFLAGS", "PC_MODULE_ID"), moduleId, 0);
         DataObject dataObj = CommonUtil.getPersistence().get("SSPPCMODULEFLAGS", c);
         if (!dataObj.isEmpty()) {
            Iterator it = dataObj.getRows("SSPPCMODULEFLAGS");

            while (it.hasNext()) {
               JSONObject flag = new JSONObject();
               Row r = (Row)it.next();
               flag.put("FLAG_BIT_VAL", r.get("FLAG_BIT_VAL"));
               flag.put("FLAG_NAME", r.get("FLAG_NAME"));
               flagList.put(flag);
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return flagList;
   }

   public static JSONObject getModuleFlagValue(Long bitvalue, Long policyId, String moduleName) {
      JSONObject moduleValues = new JSONObject();

      try {
         Long moduleId = getModuleId(moduleName);
         JSONArray flagNames = getModuleFlagNames(moduleId, policyId);

         for (int j = 0; j < flagNames.length(); j++) {
            JSONObject flag = flagNames.getJSONObject(j);
            String flagName = flag.optString("FLAG_NAME", null);
            Long flagBitVal = flag.getLong("FLAG_BIT_VAL");
            Long flagPos = getFlagPos(flagBitVal);
            moduleValues.put(flagName, getBitValue(flagPos, bitvalue));
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return moduleValues;
   }

   public static JSONArray getModuleFlagNames(Long moduleId, Long policyId) {
      JSONArray flagList = new JSONArray();

      try {
         ArrayList tablesList = new ArrayList();
         tablesList.add("SSPPCPOLICYVSMODULES");
         tablesList.add("SSPPCMODULES");
         tablesList.add("SSPPCMODULEFLAGS");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria c = new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "POLICY_ID"), policyId, 0);
         c = c.and(new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "PC_MODULE_ID"), moduleId, 0));
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, c);
         DataObject dataobject = CommonUtil.getPersistence().get(query);
         new JSONObject();
         new JSONArray();
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows("SSPPCMODULEFLAGS");

            while (it.hasNext()) {
               JSONObject flag = new JSONObject();
               Row r = (Row)it.next();
               flag.put("FLAG_BIT_VAL", r.get("FLAG_BIT_VAL"));
               flag.put("FLAG_NAME", r.get("FLAG_NAME"));
               flagList.put(flag);
            }
         }
      } catch (Exception var13) {
         var13.printStackTrace();
      }

      return flagList;
   }

   public static long getModuleBitValue(long moduleId, Long policyId) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "POLICY_ID"), policyId, 0);
         c = c.and(new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "PC_MODULE_ID"), moduleId, 0));
         DataObject dataobject = CommonUtil.getPersistence().get("SSPPCPOLICYVSMODULES", c);
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows("SSPPCPOLICYVSMODULES");
            if (it.hasNext()) {
               Row r = (Row)it.next();
               return (Long)r.get("FLAG_BIT_VALS");
            }
         }
      } catch (Exception var7) {
         var7.printStackTrace();
      }

      return 0L;
   }

   public static Long getModuleId(String moduleName) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPPCMODULES", "PC_MODULE_NAME"), moduleName, 0);
         DataObject dataobject = CommonUtil.getPersistence().get("SSPPCMODULES", c);
         if (!dataobject.isEmpty()) {
            Row r = dataobject.getFirstRow("SSPPCMODULES");
            return (Long)r.get("PC_MODULE_ID");
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return 0L;
   }

   public static JSONObject getModuleFlagValues(Long policyId, String moduleName) {
      JSONObject moduleValues = new JSONObject();

      try {
         Long moduleId = getModuleId(moduleName);
         JSONArray flagNames = getModuleFlagNames(moduleId, policyId);
         Long bitValue = getModuleBitValue(moduleId, policyId);

         for (int j = 0; j < flagNames.length(); j++) {
            JSONObject flag = flagNames.getJSONObject(j);
            String flagName = flag.optString("FLAG_NAME", null);
            Long flagBitVal = flag.getLong("FLAG_BIT_VAL");
            Long flagPos = getFlagPos(flagBitVal);
            moduleValues.put(flagName, getBitValue(flagPos, bitValue));
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return moduleValues;
   }

   public static JSONArray getModule(Long moduleId, Long policyId) {
      JSONArray flagList = new JSONArray();

      try {
         Criteria c = new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "POLICY_ID"), policyId, 0);
         c.and(new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "PC_MODULE_ID"), moduleId, 0));
         DataObject dataobject = CommonUtil.getPersistence().get("SSPPCPOLICYVSMODULES", c);
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows("SSPPCMODULEFLAGS");

            while (it.hasNext()) {
               JSONObject flag = new JSONObject();
               Row r = (Row)it.next();
               flag.put("FLAG_BIT_VAL", r.get("FLAG_BIT_VAL"));
               flag.put("FLAG_NAME", r.get("FLAG_NAME"));
               flag.put("PC_MODULE_ID", r.get("PC_MODULE_ID"));
               flagList.put(flag);
            }
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }

      return flagList;
   }

   public static void updateModule(Long policyId, Long verificationID, Long moduleId) {
      try {
         long bitVal = 0L;
         JSONArray flagNames = getModuleFlagNames(moduleId, policyId);

         for (int j = 0; j < flagNames.length(); j++) {
            JSONObject flag = flagNames.getJSONObject(j);
            Long flagBitVal = flag.getLong("FLAG_BIT_VAL");
            long flagPos = getFlagPos(flagBitVal);
            if (verificationID.equals(MFAConfigurationHandler.TOTP_VERIFICATION_ID)
               || verificationID.equals(MFAConfigurationHandler.PN_VERIFICATION_ID)
               || verificationID.equals(MFAConfigurationHandler.QR_CODE_VERIFICATION_ID)
               || verificationID.equals(MFAConfigurationHandler.FINGER_PRINT_VERIFICATION_ID)
               || verificationID.equals(MFAConfigurationHandler.MS_AUTH_VERIFICATION_ID)
               || verificationID.equals(MFAConfigurationHandler.AD_SQA_VERIFICATION_ID)
               || verificationID.equals(MFAConfigurationHandler.SAML_IDP_VERIFICATION_ID)
               || verificationID.equals(MFAConfigurationHandler.MAIL_VERIFICATION_ID)
               || verificationID.equals(MFAConfigurationHandler.SQA_VERIFICATION_ID)
               || verificationID.equals(MFAConfigurationHandler.AUTHENTICATOR_VERIFICATION_ID)
               || verificationID.equals(MFAConfigurationHandler.DUO_VERIFICATION_ID)
               || verificationID.equals(MFAConfigurationHandler.RSA_VERIFICATION_ID)
               || verificationID.equals(MFAConfigurationHandler.RADIUS_VERIFICATION_ID)
               || verificationID.equals(MFAConfigurationHandler.SMS_VERIFICATION_ID)) {
               bitVal |= 1 << (int)flagPos;
               break;
            }
         }

         setModule(moduleId, policyId, bitVal);
      } catch (Exception var11) {
         var11.printStackTrace();
      }
   }

   public static void setModule(Long moduleId, Long policyId, Long bitVals) {
      try {
         Criteria c = new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "POLICY_ID"), policyId, 0);
         c = c.and(new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "PC_MODULE_ID"), moduleId, 0));
         DataObject dataobject = CommonUtil.getPersistence().get("SSPPCPOLICYVSMODULES", c);
         if (!dataobject.isEmpty()) {
            Row r = new Row("SSPPCPOLICYVSMODULES");
            r.set("POLICY_ID", policyId);
            r.set("PC_MODULE_ID", moduleId);
            r.set("FLAG_BIT_VALS", bitVals);
            dataobject.updateRow(r);
            CommonUtil.getPersistence().update(dataobject);
         } else {
            dataobject = CommonUtil.getPersistence().constructDataObject();
            Row r = new Row("SSPPCPOLICYVSMODULES");
            r.set("POLICY_ID", policyId);
            r.set("PC_MODULE_ID", moduleId);
            r.set("FLAG_BIT_VALS", bitVals);
            dataobject.addRow(r);
            CommonUtil.getPersistence().add(dataobject);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static void addRows(long policyId) {
      try {
         Criteria c = null;
         DataObject dataobject = CommonUtil.getPersistence().get("SSPPCMODULES", c);
         Iterator it = dataobject.getRows("SSPPCMODULES");

         while (it.hasNext()) {
            Row r = (Row)it.next();
            Long pcModuleId = (Long)r.get("PC_MODULE_ID");
            c = new Criteria(Column.getColumn("SSPPCMODULEFLAGS", "PC_MODULE_ID"), pcModuleId, 0);
            DataObject dObject = CommonUtil.getPersistence().get("SSPPCMODULEFLAGS", c);
            Iterator it1 = dObject.getRows("SSPPCMODULEFLAGS");
            long flagBitVals = 0L;

            while (it1.hasNext()) {
               Row r1 = (Row)it1.next();
               boolean isDefault = (Boolean)r1.get("IS_ENABLED");
               if (isDefault) {
                  Long flagBitVal = (Long)r1.get("FLAG_BIT_VAL");
                  flagBitVals += flagBitVal;
               }
            }

            DataObject dObject1 = CommonUtil.getPersistence().constructDataObject();
            Row r2 = new Row("SSPPCPOLICYVSMODULES");
            r2.set("POLICY_ID", policyId);
            r2.set("PC_MODULE_ID", pcModuleId);
            r2.set("FLAG_BIT_VALS", flagBitVals);
            dObject1.addRow(r2);
            CommonUtil.getPersistence().add(dObject1);
         }
      } catch (Exception var14) {
         var14.printStackTrace();
      }
   }

   public static JSONArray getAllModulesFlagNames(Long policyId) {
      JSONArray flagList = new JSONArray();

      try {
         ArrayList tablesList = new ArrayList();
         tablesList.add("SSPPCPOLICYVSMODULES");
         tablesList.add("SSPPCMODULES");
         tablesList.add("SSPPCMODULEFLAGS");
         boolean[] isLeftJoins = new boolean[tablesList.size()];
         Arrays.fill(isLeftJoins, true);
         Criteria c = new Criteria(Column.getColumn("SSPPCPOLICYVSMODULES", "POLICY_ID"), policyId, 0);
         SelectQuery query = QueryConstructor.get(tablesList, isLeftJoins, c);
         DataObject dataobject = CommonUtil.getPersistence().get(query);
         new JSONObject();
         new JSONArray();
         if (!dataobject.isEmpty()) {
            Iterator it = dataobject.getRows("SSPPCMODULEFLAGS");

            while (it.hasNext()) {
               JSONObject flag = new JSONObject();
               Row r = (Row)it.next();
               flag.put("FLAG_BIT_VAL", r.get("FLAG_BIT_VAL"));
               flag.put("FLAG_NAME", r.get("FLAG_NAME"));
               flag.put("PC_MODULE_ID", r.get("PC_MODULE_ID"));
               flagList.put(flag);
            }
         }
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return flagList;
   }
}
