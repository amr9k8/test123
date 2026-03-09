package com.manageengine.adssp.server.directorysearch;

import com.manageengine.adssp.server.domain.DomainUtil;
import com.manageengine.adssp.server.exception.NativeException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.reports.ReportAttributeHandler;
import com.manageengine.adssp.server.reports.ReportUtil;
import com.manageengine.adssp.server.reports.enrollment.EnrolledUsersReportUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.TimeZoneUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.Hashtable;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public class OrganizationChartHandler {
   private static Logger logger = Logger.getLogger(OrganizationChartHandler.class.getName());
   public static String[] attrList = new String[]{"name", "objectGUID", "distinguishedName", "directReports", "manager", "title", "mail"};
   public static String photoPath = "..\\\\webapps\\\\adssp\\\\temp\\\\photos\\\\";
   public static String photoFormat = ".jpeg";
   public static String photoAttrib = "";

   public static JSONObject getAllLevelManagers(
      String domainName,
      ArrayList<String> domainVsOus,
      Long hideDisabledUsers,
      JSONObject managerVsCount,
      JSONObject urlProps,
      String userDN,
      Long isPhotoDisabled
   ) throws Exception {
      JSONObject finalList = new JSONObject();

      try {
         JSONArray allLevelManagers = new JSONArray();
         JSONArray loopedManagers = new JSONArray();
         new JSONArray();
         List allManagers = new ArrayList();
         ArrayList contactsWithManagers = new ArrayList();
         Boolean isLoopedManager = false;
         ArrayList disabledUsers = new ArrayList();

         for (String domainVsOu : domainVsOus) {
            allManagers.addAll(UserUtil.getManagers(domainName, attrList, domainVsOu, hideDisabledUsers));
            contactsWithManagers.addAll(UserUtil.getContactsWithManagers(domainName, domainVsOu));
         }

         if (hideDisabledUsers.equals(1L)) {
            disabledUsers = UserUtil.getDisabledUsers(domainName);
         }

         ArrayList thisLvlManagers = new ArrayList();

         while (allManagers.size() > 0) {
            JSONArray levelManagers = new JSONArray();
            ArrayList prevLvlManagers = new ArrayList(thisLvlManagers);
            thisLvlManagers.clear();

            for (int j = 0; j < allManagers.size(); j++) {
               Properties p = (Properties)allManagers.get(j);
               String name = (String)((ArrayList)p.get("name")).get(0);
               Object manager = p.get("manager");
               String managerName = manager != null ? (String)((ArrayList)manager).get(0) : "";
               if (manager == null || managerName.equals(name) || prevLvlManagers.contains(managerName)) {
                  JSONObject json = getJSONObjectFromPropertiesOfArrayList(p);
                  levelManagers.put(json);
                  thisLvlManagers.add(json.getJSONArray("name").getString(0));
                  allManagers.remove(j);
                  j--;
               }
            }

            if (thisLvlManagers.isEmpty()) {
               if (userDN != null && allManagers.toString().contains(userDN)) {
                  isLoopedManager = true;
                  logger.log(Level.INFO, "Logged In User is a Looped manager");
               }

               loopedManagers = new JSONArray(allManagers);
               logger.log(
                  Level.INFO, "Number of Managers that won't be displayed in Org Chart since they don't follow a standard Hierarchy : " + allManagers.size()
               );
               logger.log(Level.INFO, "Managers in Non-Standard Hierarchy" + allManagers.toString());
               break;
            }

            allLevelManagers.put(levelManagers);
         }

         JSONArray finalAllLevelManagers = setOtherPropsForManagers(
            allLevelManagers, managerVsCount, urlProps, contactsWithManagers, disabledUsers, domainVsOus, domainName, isPhotoDisabled
         );
         finalList.put("ALL_LVL_MANAGERS", finalAllLevelManagers);
         finalList.put("LOOPED_MANAGERS", loopedManagers);
         finalList.put("IS_LOOPED_MANAGER", isLoopedManager);
      } catch (Exception var24) {
         if (var24 instanceof NativeException) {
            throw var24;
         }

         var24.printStackTrace();
      }

      return finalList;
   }

   public static void setNestedDirectReports(
      String userDN,
      String domainName,
      JSONObject resultProps,
      ArrayList domainVsOus,
      Long hideDisabledUsers,
      JSONObject urlProps,
      JSONObject managerVsCount,
      Long isPhotoDisabled
   ) throws Exception {
      try {
         JSONArray managersVsUsers = getNestedDirectReports(domainName, userDN, domainVsOus, hideDisabledUsers);
         if (managersVsUsers.length() == 0 && resultProps != null && resultProps.length() > 0) {
            boolean isManagersAvail = false;
            JSONArray managers = resultProps.getJSONArray("MANAGERS");

            for (int i = 0; i < managers.length(); i++) {
               JSONObject p = managers.getJSONObject(i);
               JSONArray dnObj = p.getJSONArray("distinguishedName");
               if (dnObj != null && dnObj.get(0).equals(userDN)) {
                  resultProps.put("IS_HIGH_LEVEL_MANAGER", true);
                  isManagersAvail = true;
                  String guid = p.getJSONArray("objectGUID").getString(0);
                  resultProps.put("HIGH_LVL_MGR_GUID", guid);
                  break;
               }
            }

            if (!isManagersAvail) {
               JSONArray unManUsers = resultProps.getJSONArray("UNMANAGED_USERS");
               Boolean hideUnmanagedUsers = resultProps.getBoolean("HIDE_UNMANAGED_USERS");
               if (unManUsers.length() == 0 && !hideUnmanagedUsers) {
                  unManUsers = getUnManagedUsers(domainName, attrList, domainVsOus, hideDisabledUsers, urlProps, isPhotoDisabled);
                  resultProps.put("UNMANAGED_USERS", unManUsers);
               }
            } else {
               JSONArray finalList = new JSONArray();
               ArrayList res = UserUtil.getDirectReports(domainName, attrList, userDN, domainVsOus, hideDisabledUsers);

               for (int j = 0; j < res.size(); j++) {
                  Properties p = (Properties)res.get(j);
                  JSONObject json = getJSONObjectFromPropertiesOfArrayList(p);
                  finalList.put(json);
               }

               JSONObject manVsUsers = new JSONObject();
               manVsUsers.put("DN", userDN);
               manVsUsers.put("DATA", finalList);
               manVsUsers.put("OBJECT_GUID", resultProps.optString("HIGH_LVL_MGR_GUID", null));
               managersVsUsers.put(manVsUsers);
            }
         }

         resultProps.put("MANAGERS_VS_USERS", managersVsUsers);
         if (managersVsUsers.length() != 0 && resultProps != null && resultProps.length() > 0) {
            JSONArray modifiedArr = new JSONArray();

            for (int ix = 0; ix < managersVsUsers.length(); ix++) {
               JSONObject json = managersVsUsers.getJSONObject(ix);
               setOtherProps(json, managerVsCount, urlProps, isPhotoDisabled);
               modifiedArr.put(json);
            }

            resultProps.put("MANAGERS_VS_USERS", modifiedArr);
         }
      } catch (Exception var16) {
         if (var16 instanceof NativeException) {
            throw var16;
         }

         var16.printStackTrace();
      }
   }

   public static JSONArray getUnManagedUsers(
      String domainName, String[] props, ArrayList<String> domainVsOus, Long hideDisabledUsers, JSONObject urlProps, Long isPhotoDisabled
   ) throws Exception {
      JSONArray list = new JSONArray();

      for (String domainOus : domainVsOus) {
         ArrayList userList = UserUtil.getUnManagedUsers(domainName, attrList, false, domainOus, hideDisabledUsers);

         for (int i = 0; i < userList.size(); i++) {
            Properties p = (Properties)userList.get(i);
            JSONObject json = getJSONObjectFromPropertiesOfArrayList(p);
            if (json.has("objectGUID") && isPhotoDisabled.equals(0L)) {
               getPhotoPath(json);
            }

            list.put(json);
         }
      }

      return list;
   }

   public static ArrayList getDisplayColumns(Long pID, String[] objs) {
      ArrayList displayColumns = new ArrayList();

      try {
         ArrayList allUserAtts = (ArrayList)DirectorySearchHandler.getInstance().getAllAttributes(objs).get(objs[0]);
         JSONObject searchProfile = DirectorySearchHandler.getInstance().getSearchProfileDetails(pID);
         JSONObject objDet = searchProfile.getJSONObject("user");
         JSONArray colDisNameJson = objDet.getJSONArray("SEL_DIS_COLS");
         ArrayList<String> colDisName = CommonUtil.jsonArrayToArrayList(colDisNameJson);
         DirectorySearchListener listener = new DirectorySearchListener();
         displayColumns = listener.getDisplayColumnNames(allUserAtts, colDisName);
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return displayColumns;
   }

   public static JSONObject getUserAttributeValues(String domainName, String userDN, ArrayList displayColumns, HttpServletRequest request) throws Exception {
      JSONObject userProps = new JSONObject();
      Hashtable customAttribDataTypeMap = ReportAttributeHandler.getCustomAttributesDataType();

      try {
         ArrayList attributeList = new ArrayList();
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         JSONObject requestObject = new JSONObject();
         CommonUtil.parseRequest(request, requestObject);

         for (int j = 0; j < displayColumns.size(); j++) {
            JSONObject prop = (JSONObject)displayColumns.get(j);
            String ldapName = (String)prop.get("ATTRIB_LDAP_NAME");
            if (!attributeList.contains(ldapName)) {
               attributeList.add(ldapName);
            }
         }

         if (!attributeList.contains("objectGUID")) {
            attributeList.add("objectGUID");
         }

         if (attributeList.contains("pwdLastSet")) {
            if (!attributeList.contains("userAccountControl")) {
               attributeList.add("userAccountControl");
            }

            if (!attributeList.contains("msDS-ResultantPSO")) {
               attributeList.add("msDS-ResultantPSO");
            }
         }

         String photoAttrib = DirectorySearchHandler.getInstance().getPhotoAttrib(1L);
         if (photoAttrib != null && !attributeList.contains(photoAttrib)) {
            attributeList.add(photoAttrib);
         }

         String[] userAtts = attributeList.toArray(new String[attributeList.size()]);
         String[] longDataTypeColumns = ReportUtil.longDataTypeColumns;
         ArrayList longDataTypeColsArray = new ArrayList();

         for (int i = 0; i < longDataTypeColumns.length; i++) {
            longDataTypeColsArray.add(longDataTypeColumns[i]);
         }

         Properties props = UserUtil.getUserAttValues(domainName, userAtts, "(distinguishedName=" + StringUtil.ldapEscape(userDN) + ")");
         DirectorySearchListener listener = new DirectorySearchListener();
         listener.domainName = domainName;

         for (int jx = 0; jx < displayColumns.size(); jx++) {
            JSONObject prop = (JSONObject)displayColumns.get(jx);
            String ldapName = (String)prop.get("ATTRIB_LDAP_NAME");
            String colName = (String)prop.get("ATTRIB_COLUMN_NAME");
            ArrayList values = (ArrayList)props.get(ldapName);
            values = listener.getDBCustomizedValues(colName, ldapName, props);
            String val = "-";
            if (values != null && !values.isEmpty()) {
               val = values.get(0) == null ? "-" : values.get(0).toString();
               if (colName.equals("ACCOUNT_EXPIRY_DATE") && !val.equals("-")) {
                  if (!val.equals("0") && Long.parseLong(val) < 5223372036854775807L) {
                     val = TimeZoneUtil.getTimeInCustomFormat(CommonUtil.getSystemTimeFromFileTime(Long.parseLong(val)), requestObject);
                     val = CommonUtil.getLocalizedString(val);
                  } else {
                     val = rb.getString("adssp.reports.adreport.status.never_expires");
                  }
               } else if (colName.equals("PASSWORD_EXPIRY_DATE") && !val.equals("-")) {
                  if (val.equals("0")) {
                     val = rb.getString("adssp.reports.adreport.status.never_expires");
                  } else {
                     val = TimeZoneUtil.getTimeInCustomFormat(Long.parseLong(val), requestObject);
                     val = CommonUtil.getLocalizedString(val);
                  }
               } else if (longDataTypeColsArray.contains(colName) && !val.equals("-")) {
                  val = TimeZoneUtil.getTimeInCustomFormat(CommonUtil.getSystemTimeFromFileTime(Long.parseLong(val)), requestObject);
                  val = CommonUtil.getLocalizedString(val);
               } else if ("DATETIME".equals((String)customAttribDataTypeMap.get(ldapName.toLowerCase())) && !val.equals("-")) {
                  val = ReportAttributeHandler.getCustomAttribDate(ldapName, val, request, rb);
                  if (val == null) {
                     val = "-";
                  }
               }
            }

            userProps.put(colName, val);
         }

         userProps.put("objectGUID", ((ArrayList)props.get("objectGUID")).get(0));
      } catch (Exception var21) {
         if (var21 instanceof NativeException) {
            throw var21;
         }

         var21.printStackTrace();
      }

      return userProps;
   }

   public static JSONArray getNestedDirectReports(String domainName, String userDN, ArrayList domainVsOus, Long hideDisabledUsers) throws Exception {
      JSONArray jsonArr = new JSONArray();

      try {
         String hideDisabledUsersQuery = hideDisabledUsers.equals(1L) ? "(!(userAccountControl:1.2.840.113556.1.4.803:=2))" : "";
         Properties prop = UserUtil.getUserAttValues(
            domainName, attrList, "(distinguishedName=" + StringUtil.ldapEscape(userDN) + ")" + hideDisabledUsersQuery, domainVsOus
         );
         String userName = null;
         String managerName = null;
         if (!prop.isEmpty()) {
            userName = (String)((ArrayList)prop.get("name")).get(0);
            managerName = prop.get("manager") != null ? (String)((ArrayList)prop.get("manager")).get(0) : null;
            if (managerName != null) {
               JSONArray finalList = new JSONArray();
               ArrayList res = UserUtil.getDirectReports(domainName, attrList, userDN, domainVsOus, hideDisabledUsers);

               for (int j = 0; j < res.size(); j++) {
                  Properties p = (Properties)res.get(j);
                  JSONObject json = getJSONObjectFromPropertiesOfArrayList(p);
                  finalList.put(json);
               }

               JSONObject managersVsUsers = new JSONObject();
               managersVsUsers.put("DN", userDN);
               managersVsUsers.put("DATA", finalList);
               managersVsUsers.put("OBJECT_GUID", (String)((ArrayList)prop.get("objectGUID")).get(0));
               jsonArr.put(managersVsUsers);
            }
         }

         while (managerName != null && !managerName.equals(userName)) {
            prop = UserUtil.getUserAttValues(domainName, attrList, "(name=" + StringUtil.ldapEscape(managerName) + ")" + hideDisabledUsersQuery, domainVsOus);
            String nextChild = userName;
            userName = managerName;
            userDN = (String)((ArrayList)prop.get("distinguishedName")).get(0);
            managerName = prop.get("manager") != null ? (String)((ArrayList)prop.get("manager")).get(0) : null;
            ArrayList list = UserUtil.getDirectReports(domainName, attrList, userDN, domainVsOus, hideDisabledUsers);
            if (list != null && list.size() > 0) {
               JSONArray finalList = new JSONArray();

               for (int i = 0; i < list.size(); i++) {
                  Properties p = (Properties)list.get(i);
                  JSONObject json = getJSONObjectFromPropertiesOfArrayList(p);
                  finalList.put(json);
               }

               JSONObject managersVsUsers = new JSONObject();
               managersVsUsers.put("DN", userDN);
               managersVsUsers.put("DATA", finalList);
               managersVsUsers.put("OBJECT_GUID", (String)((ArrayList)prop.get("objectGUID")).get(0));
               managersVsUsers.put("NEXT_SEL_CHILD", nextChild);
               jsonArr.put(managersVsUsers);
            }
         }
      } catch (Exception var15) {
         if (var15 instanceof NativeException) {
            throw var15;
         }

         var15.printStackTrace();
      }

      return jsonArr;
   }

   public static JSONArray setOtherPropsForManagers(
      JSONArray allLevelManagers,
      JSONObject managerVsCount,
      JSONObject urlProps,
      ArrayList contactsWithManagers,
      ArrayList disabledUsers,
      ArrayList domainVsOus,
      String domainName,
      Long isPhotoDisabled
   ) {
      JSONArray finalAllLevelManagers = new JSONArray();

      try {
         String sidTableName = DomainUtil.getDomainUserTableName(domainName);
         String[] staleUsersDN = EnrolledUsersReportUtil.getStaleUsersDN(sidTableName);
         ArrayList staleUsersDNList = new ArrayList<>(Arrays.asList(staleUsersDN));
         ArrayList disabledUserAccs = new ArrayList();

         for (int d = 0; d < disabledUsers.size(); d++) {
            Properties p = (Properties)disabledUsers.get(d);
            disabledUserAccs.add((String)((ArrayList)p.get("distinguishedName")).get(0));
         }

         ArrayList contacts = new ArrayList();

         for (int c = 0; c < contactsWithManagers.size(); c++) {
            Properties p = (Properties)contactsWithManagers.get(c);
            contacts.add((String)((ArrayList)p.get("distinguishedName")).get(0));
         }

         for (int i = allLevelManagers.length() - 1; i >= 0; i--) {
            JSONArray mgrArr = allLevelManagers.getJSONArray(i);
            JSONArray newMgrArr = new JSONArray();

            for (int j = 0; j < mgrArr.length(); j++) {
               JSONObject mgr = mgrArr.getJSONObject(j);
               JSONArray dReports = mgr.getJSONArray("directReports");
               String dn = mgr.getJSONArray("distinguishedName").getString(0);
               String domainDCName = "DC=" + dn.split("DC=", 2)[1];
               JSONObject countObj = new JSONObject();
               int count = 0;
               int modDRCnt = 0;

               for (int k = 0; k < dReports.length(); k++) {
                  String drDn = dReports.getString(k);
                  String drOUName = drDn.contains("OU=") ? "OU=" + drDn.split("OU=", 2)[1] : "CN=" + drDn.split("CN=")[drDn.split("CN=").length - 1];
                  Boolean isParAvailable = false;

                  for (int z = -1; (z = drDn.indexOf("OU=", z + 1)) != -1; z++) {
                     if (domainVsOus.contains(drDn.substring(z, drDn.length()))) {
                        isParAvailable = true;
                     }
                  }

                  Boolean ouAvailable = isParAvailable || domainVsOus.contains(drOUName) || domainVsOus.contains(domainDCName);
                  if (!drDn.equals(dn) && !contacts.contains(drDn) && !disabledUserAccs.contains(drDn) && ouAvailable && !staleUsersDNList.contains(drDn)) {
                     count++;
                     if (managerVsCount.has(drDn)) {
                        int drCount = managerVsCount.getJSONObject(drDn).getInt("TOTAL_MEMBERS_COUNT");
                        count += drCount;
                     }
                  } else {
                     modDRCnt++;
                  }
               }

               mgr.put("TOTAL_MEMBERS_COUNT", count);
               mgr.put("DIRECT_REPORTS_COUNT", dReports.length() - modDRCnt);
               countObj.put("TOTAL_MEMBERS_COUNT", count);
               countObj.put("DIRECT_REPORTS_COUNT", dReports.length() - modDRCnt);
               managerVsCount.put(dn, countObj);
               if (mgr.has("objectGUID") && isPhotoDisabled.equals(0L)) {
                  getPhotoPath(mgr);
               }

               newMgrArr.put(mgr);
            }

            finalAllLevelManagers.put(newMgrArr);
         }
      } catch (Exception var31) {
         var31.printStackTrace();
      }

      return finalAllLevelManagers;
   }

   public static void setOtherProps(JSONObject json, JSONObject manVsCount, JSONObject urlProps, Long isPhotoDisabled) {
      try {
         JSONArray result = new JSONArray();
         JSONArray list = json.getJSONArray("DATA");
         String mDN = json.optString("DN", null);

         for (int i = 0; i < list.length(); i++) {
            JSONObject eachMember = list.getJSONObject(i);
            String dn = eachMember.getJSONArray("distinguishedName").getString(0);
            if (!mDN.equals(dn)) {
               int memCount = 0;
               int drCount = 0;
               if (manVsCount.has(dn)) {
                  memCount = manVsCount.getJSONObject(dn).getInt("TOTAL_MEMBERS_COUNT");
                  drCount = manVsCount.getJSONObject(dn).getInt("DIRECT_REPORTS_COUNT");
               }

               eachMember.put("TOTAL_MEMBERS_COUNT", memCount);
               eachMember.put("DIRECT_REPORTS_COUNT", drCount);
               if (eachMember.has("objectGUID") && isPhotoDisabled.equals(0L)) {
                  getPhotoPath(eachMember);
               }

               result.put(eachMember);
            }
         }

         json.put("DATA", result);
      } catch (Exception var12) {
         var12.printStackTrace();
      }
   }

   public static void getPhotoPath(JSONObject result) {
      try {
         if (result.has(photoAttrib)) {
            String photoPathVal = photoPath + result.getJSONArray("objectGUID").getString(0) + photoFormat;
            photoPathVal = photoPathVal.replace("..\\\\webapps\\\\adssp\\\\", "").replace("\\\\", "/") + "?cT=" + System.currentTimeMillis();
            result.put("PHOTO_EXIST", true);
            result.put("PHOTO_PATH", "../" + photoPathVal);
         } else {
            result.put("PHOTO_EXIST", false);
         }
      } catch (Exception var2) {
         var2.printStackTrace();
      }
   }

   public static JSONObject getJSONObjectFromPropertiesOfArrayList(Properties props) {
      JSONObject json = new JSONObject();

      try {
         Enumeration<String> enums = (Enumeration<String>)props.propertyNames();

         while (enums.hasMoreElements()) {
            String key = enums.nextElement();
            ArrayList value = (ArrayList)props.get(key);
            json.put(key, value);
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return json;
   }
}
