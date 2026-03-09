package com.manageengine.ads.fw.mobile.mobilemanager.mdm;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.DataSet;
import com.adventnet.ds.query.DeleteQuery;
import com.adventnet.ds.query.DeleteQueryImpl;
import com.adventnet.ds.query.Join;
import com.adventnet.ds.query.Range;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SelectQueryImpl;
import com.adventnet.ds.query.SortColumn;
import com.adventnet.ds.query.Table;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.util.TimeUtil;
import com.manageengine.ads.fw.mobile.mobilemanager.enrollment.DeviceEnrollHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileConfigHandler;
import com.manageengine.ads.fw.mobile.mobilemanager.profile.ios.IOSProfileInstallationHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.net.URLDecoder;
import java.sql.Connection;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class DeviceHandler {
   private static Logger out = Logger.getLogger(DeviceHandler.class.getName());
   public static boolean isStatusUpdateThreadRunning = false;
   private static MDMDataSource mdmDataSource = null;

   public static int getRecordCount(SelectQuery sqUsers, String tableName) {
      Connection connection = null;
      DataSet dataSet = null;

      int count;
      try {
         if (sqUsers != null) {
            sqUsers.setRange(new Range(1, 0));
            RelationalAPI relAPI = RelationalAPI.getInstance();
            connection = relAPI.getConnection();
            dataSet = relAPI.executeQuery(sqUsers, connection);
            count = 0;

            while (dataSet.next()) {
               count++;
            }

            dataSet.close();
            return count;
         }

         DataObject deviceDObj = CommonUtil.getPersistence(new boolean[0]).get(tableName, (Criteria)null);
         count = deviceDObj.size(tableName);
      } catch (Exception var17) {
         out.log(Level.WARNING, var17.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var17.getStackTrace()));
         return -1;
      } finally {
         try {
            if (dataSet != null && !dataSet.isClosed()) {
               dataSet.close();
            }

            if (connection != null) {
               connection.close();
            }
         } catch (Exception var16) {
            out.log(Level.WARNING, var16.toString());
            out.log(Level.WARNING, Arrays.toString((Object[])var16.getStackTrace()));
         }
      }

      return count;
   }

   public static void addNotifiedUsers(JSONArray usrArr, String domainName, String[] usrGuids) throws Exception {
      addNotifiedUsers(usrArr, domainName, usrGuids, null);
   }

   public static void addNotifiedUsers(JSONArray usrArr, String domainName, String[] usrGuids, String sendMailError) {
      try {
         Criteria crit = new Criteria(Column.getColumn("ADSMPMNotifiedUsers", "OBJECT_GUID"), usrGuids, 8);
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMNotifiedUsers", crit);
         Long curTime = System.currentTimeMillis();
         Iterator notifiedItr = dObj.getRows("ADSMPMNotifiedUsers");
         ArrayList<String> usrGuidList = new ArrayList<>();

         while (notifiedItr.hasNext()) {
            Row r = (Row)notifiedItr.next();
            r.set("NOTIFIED_TIME", curTime);
            usrGuidList.add((String)r.get("OBJECT_GUID"));
            dObj.updateRow(r);
         }

         CommonUtil.getPersistence(new boolean[0]).update(dObj);
         dObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();

         for (int i = 0; i < usrArr.length(); i++) {
            JSONObject usrObj = usrArr.getJSONObject(i);
            if (!usrGuidList.contains(usrObj.optString("OBJECT_GUID", null))) {
               Row r = new Row("ADSMPMNotifiedUsers");
               r.set("USER_NAME", usrObj.optString("USER_NAME", null));
               r.set("DOMAIN_NAME", domainName);
               r.set("OBJECT_GUID", usrObj.optString("OBJECT_GUID", null));
               if (usrObj.has("STATUS_MESSAGE") && usrObj.optString("STATUS_MESSAGE", null) != null) {
                  r.set("STATUS_MESSAGE", usrObj.optString("STATUS_MESSAGE", null));
               } else {
                  r.set("STATUS_MESSAGE", sendMailError);
               }

               r.set("NOTIFIED_TIME", curTime);
               dObj.addRow(r);
            } else {
               Criteria cri = new Criteria(new Column("ADSMPMNotifiedUsers", "OBJECT_GUID"), usrObj.optString("OBJECT_GUID", null), 0);
               DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMNotifiedUsers", cri);
               if (!dataObject.isEmpty()) {
                  Row row = dataObject.getFirstRow("ADSMPMNotifiedUsers");
                  if (usrObj.has("STATUS_MESSAGE") && usrObj.optString("STATUS_MESSAGE", null) != null) {
                     row.set("STATUS_MESSAGE", usrObj.optString("STATUS_MESSAGE", null));
                  } else {
                     row.set("STATUS_MESSAGE", sendMailError);
                  }

                  dataObject.updateRow(row);
                  CommonUtil.getPersistence(new boolean[0]).update(dataObject);
               }
            }
         }

         CommonUtil.getPersistence(new boolean[0]).add(dObj);
      } catch (Exception var14) {
         out.log(Level.WARNING, var14.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var14.getStackTrace()));
      }
   }

   public static void addExternalNotifiedUsers(JSONArray usrArr, String mpmUserListStr, String domainName, String[] usrGuids, JSONObject guidUserKeyMappingObj) {
      addExternalNotifiedUsers(usrArr, mpmUserListStr, domainName, usrGuids, guidUserKeyMappingObj, null);
   }

   public static void addExternalNotifiedUsers(
      JSONArray usrArr, String mpmUserListStr, String domainName, String[] usrGuids, JSONObject guidUserKeyMappingObj, String sendMailError
   ) {
      JSONObject mpmUserList = null;

      try {
         if (mpmUserListStr != null) {
            mpmUserList = new JSONObject(mpmUserListStr);
            mpmUserList = (JSONObject)mpmUserList.get("MPM_USER_LIST");
         }

         Criteria crit = new Criteria(Column.getColumn("ADSMPMNotifiedUsers", "OBJECT_GUID"), usrGuids, 8);
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMNotifiedUsers", crit);
         Long curTime = System.currentTimeMillis();
         Iterator notifiedItr = dObj.getRows("ADSMPMNotifiedUsers");
         ArrayList<String> usrGuidList = new ArrayList<>();

         while (notifiedItr.hasNext()) {
            Row r = (Row)notifiedItr.next();
            String objGuid = (String)r.get("OBJECT_GUID");
            if (mpmUserList != null) {
               String userKey = (String)guidUserKeyMappingObj.get(objGuid);
               String token = (String)((JSONObject)mpmUserList.get(userKey)).get("MPM_USER_TOKEN");
               r.set("EXTERNAL_USER_TOKEN", token);
            }

            r.set("NOTIFIED_TIME", curTime);
            usrGuidList.add(objGuid);
            dObj.updateRow(r);
         }

         CommonUtil.getPersistence(new boolean[0]).update(dObj);
         dObj = CommonUtil.getPersistence(new boolean[0]).constructDataObject();

         for (int i = 0; i < usrArr.length(); i++) {
            JSONObject usrObj = usrArr.getJSONObject(i);
            if (!usrGuidList.contains(usrObj.optString("OBJECT_GUID", null))) {
               String guid = usrObj.optString("OBJECT_GUID", null);
               Row r = new Row("ADSMPMNotifiedUsers");
               r.set("USER_NAME", usrObj.optString("USER_NAME", null));
               r.set("DOMAIN_NAME", domainName);
               r.set("OBJECT_GUID", guid);
               r.set("NOTIFIED_TIME", curTime);
               if (mpmUserList != null) {
                  String userKey = (String)guidUserKeyMappingObj.get(guid);
                  String userToken = (String)((JSONObject)mpmUserList.get(userKey)).get("MPM_USER_TOKEN");
                  r.set("EXTERNAL_USER_TOKEN", userToken);
               }

               if (usrObj.has("STATUS_MESSAGE") && usrObj.optString("STATUS_MESSAGE", null) != null) {
                  r.set("STATUS_MESSAGE", usrObj.optString("STATUS_MESSAGE", null));
               } else {
                  r.set("STATUS_MESSAGE", sendMailError);
               }

               dObj.addRow(r);
            } else {
               Criteria cri = new Criteria(new Column("ADSMPMNotifiedUsers", "OBJECT_GUID"), usrObj.optString("OBJECT_GUID", null), 0);
               DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMNotifiedUsers", cri);
               if (!dataObject.isEmpty()) {
                  Row row = dataObject.getFirstRow("ADSMPMNotifiedUsers");
                  if (usrObj.has("STATUS_MESSAGE") && usrObj.optString("STATUS_MESSAGE", null) != null) {
                     row.set("STATUS_MESSAGE", usrObj.optString("STATUS_MESSAGE", null));
                  } else {
                     row.set("STATUS_MESSAGE", sendMailError);
                  }

                  dataObject.updateRow(row);
                  CommonUtil.getPersistence(new boolean[0]).update(dataObject);
               }
            }
         }

         CommonUtil.getPersistence(new boolean[0]).add(dObj);
      } catch (Exception var18) {
         out.log(Level.WARNING, var18.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var18.getStackTrace()));
      }
   }

   public static int isEnrolledDevice(String domainName, String userName) {
      try {
         SelectQuery sqUsers = new SelectQueryImpl(Table.getTable("AaaLogin"));
         sqUsers.addSelectColumn(Column.getColumn("AaaLogin", "*"));
         sqUsers.addSelectColumn(Column.getColumn("ADSMPMEnrolledDevices", "*"));
         sqUsers.addJoin(new Join("AaaLogin", "ADSMPMEnrolledDevices", new String[]{"USER_ID"}, new String[]{"USER_ID"}, 2));
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "NAME"), userName, 0, false);
         crit = crit.and(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0, false);
         sqUsers.setCriteria(crit);
         DataObject usersDObj = CommonUtil.getPersistence(new boolean[0]).get(sqUsers);
         if (usersDObj.size("ADSMPMEnrolledDevices") > 0) {
            return 0;
         }
      } catch (Exception var5) {
         out.log(Level.WARNING, var5.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var5.getStackTrace()));
      }

      return 1;
   }

   public static JSONArray getDomainDetails(Long loginId) {
      JSONArray domainDetails = new JSONArray();

      try {
         return getMDMDSInstance().getDomainList(loginId);
      } catch (Exception var3) {
         out.log(Level.WARNING, var3.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var3.getStackTrace()));
         return domainDetails;
      }
   }

   public static void addDeviceToDb(JSONObject command, String installationID) throws Exception {
      try {
         out.log(Level.INFO, "addDevicetoDB is being called");
         String token = command.optString("Token", null);
         String pushMagic = command.optString("PushMagic", null);
         JSONObject iIDUSERMAPING = IOSProfileInstallationHandler.iIDUSERMAPING;
         String[] userDomainName = iIDUSERMAPING.optString(installationID).split("-@-");
         String userName = userDomainName[0];
         String domainName = userDomainName[1];
         Criteria c = null;
         String domainUserTable = domainName.toUpperCase().concat(".Users").replace(".", "_");
         c = new Criteria(Column.getColumn(domainUserTable, "SAM_ACCOUNT_NAME"), userName, 0);
         DataObject dObj1 = CommonUtil.getPersistence(new boolean[0]).get(domainUserTable, c);
         DataObject usersDObj = CommonUtil.getPersistence(new boolean[0]).get("AaaLogin", (Criteria)null);
         Iterator<?> it1 = dObj1.getRows(domainUserTable, c);
         if (it1.hasNext()) {
            Row r1 = (Row)it1.next();
            String displayName = r1.get("DISPLAY_NAME") == null ? userName : r1.get("DISPLAY_NAME").toString();
            c = new Criteria(Column.getColumn("AaaLogin", "NAME"), userName, 0);
            c = c.and(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
            DataObject dObj2 = CommonUtil.getPersistence(new boolean[0]).get("AaaLogin", c);
            Criteria devCrit = new Criteria(Column.getColumn("ADSMPMEnrolledDevices", "DEVICE_TOKEN"), token, 0);
            DataObject deviceDObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMEnrolledDevices", devCrit);
            Iterator<?> it2 = dObj2.getRows("AaaLogin", c);
            if (it2.hasNext()) {
               Row r3 = (Row)it2.next();
               Row r2 = new Row("ADSMPMEnrolledDevices");
               r2.set("USER_ID", r3.get("LOGIN_ID"));
               r2.set("PUSH_MAGIC", pushMagic);
               r2.set("DEVICE_NAME", displayName);
               r2.set("DEVICE_TOKEN", token);
               r2.set("INSTALLATION_ID", installationID);
               if (deviceDObj.isEmpty()) {
                  r2.set("ENROLLED_TIME", System.currentTimeMillis());
                  deviceDObj.addRow(r2);
                  CommonUtil.getPersistence(new boolean[0]).add(deviceDObj);
               } else {
                  Row row = deviceDObj.getFirstRow("ADSMPMEnrolledDevices");
                  r2.set("DEVICE_ID", row.get("DEVICE_ID"));
                  r2.set("ENROLLED_TIME", row.get("ENROLLED_TIME"));
                  deviceDObj.updateRow(r2);
                  CommonUtil.getPersistence(new boolean[0]).update(deviceDObj);
               }

               iIDUSERMAPING.remove(installationID);
            }

            String deviceID = getDeviceDetails(installationID).optString("DEVICE_ID", null);
            out.log(Level.INFO, "Installing ADSelfServicePlus app on device - " + deviceID);
            PushManager.addPendingApps(new JSONArray().put("1"), new String[]{deviceID}, "DEVICEINFO");
            PushManager.addPendingApps(new JSONArray().put("1"), new String[]{deviceID}, "install");
            pushApps(new String[]{deviceID});
         }
      } catch (Exception var22) {
         out.log(Level.WARNING, var22.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var22.getStackTrace()));
      }
   }

   public static void updateDeviceName(String installationID, String deviceName) {
      try {
         Criteria c = new Criteria(Column.getColumn("ADSMPMEnrolledDevices", "INSTALLATION_ID"), installationID, 0);
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMEnrolledDevices", c);
         Row updateRow = dObj.getFirstRow("ADSMPMEnrolledDevices");
         updateRow.set("DEVICE_NAME", deviceName);
         dObj.updateRow(updateRow);
         CommonUtil.getPersistence(new boolean[0]).update(dObj);
      } catch (Exception var5) {
         out.log(Level.WARNING, var5.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var5.getStackTrace()));
      }
   }

   public static JSONObject removeDeviceFromDB(JSONObject command, String installationID) throws Exception {
      JSONObject jstatus = new JSONObject();

      try {
         String userid = "";
         Criteria c = new Criteria(Column.getColumn("ADSMPMEnrolledDevices", "INSTALLATION_ID"), installationID, 0);
         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMEnrolledDevices", c);
         Iterator<?> it = dObj.getRows("ADSMPMEnrolledDevices", c);
         if (it.hasNext()) {
            Row r = (Row)it.next();
            userid = r.get("USER_ID").toString();
         }

         CommonUtil.getPersistence(new boolean[0]).delete(c);
      } catch (Exception var8) {
         out.log(Level.WARNING, var8.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var8.getStackTrace()));
      }

      return jstatus;
   }

   private static ArrayList<String> getConfiguredUsers(String domainName) {
      ArrayList<String> jArr = new ArrayList<>();

      try {
         SelectQuery sqLink = new SelectQueryImpl(Table.getTable("AaaLogin"));
         sqLink.setCriteria(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0));
         sqLink.addSelectColumn(Column.getColumn("AaaLogin", "*"));
         sqLink.addJoin(new Join("AaaLogin", "ADSMPMEnrolledDevices", new String[]{"LOGIN_ID"}, new String[]{"USER_ID"}, 2));
         DataObject userDO = CommonUtil.getPersistence(new boolean[0]).get(sqLink);
         Iterator<Row> it = userDO.getRows("AaaLogin");

         while (it.hasNext()) {
            Row r = it.next();
            jArr.add(r.get("NAME").toString());
         }
      } catch (Exception var6) {
         out.log(Level.WARNING, var6.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var6.getStackTrace()));
      }

      return jArr;
   }

   public static void pushAppsToDomain(String[] userNames, String domainName) {
      try {
         boolean isExternalMDMServer = IOSProfileConfigHandler.isExternalMDMServerConfigured();
         String[] devArr = getDeviceIds(userNames, domainName);
         if (isExternalMDMServer) {
            String selectedUserTokens = getInstallationIDs(devArr);
            PushManager.pushAppExternalMDM(new JSONArray().put("1"), selectedUserTokens);
         } else {
            PushManager.addPendingApps(new JSONArray().put("1"), devArr, "install");
            PushManager.addPendingApps(new JSONArray().put("1"), devArr, "DEVICEINFO");
            pushApps(devArr);
         }
      } catch (Exception var5) {
         out.log(Level.WARNING, var5.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var5.getStackTrace()));
      }
   }

   public static JSONObject pushApps(String[] selectedUsersArray) throws Exception {
      JSONObject jSTATUS = new JSONObject();
      JSONArray mobdetails = new JSONArray();
      new JSONObject();
      Integer i = 0;

      try {
         while (i < selectedUsersArray.length) {
            JSONObject mobapp = new JSONObject();
            JSONObject appDetails = getDeviceDetails(selectedUsersArray[i]);
            mobapp.put("PUSH_MAGIC", appDetails.optString("PUSH_MAGIC", null));
            mobapp.put("DEVICE_TOKEN", appDetails.optString("DEVICE_TOKEN", null));
            mobapp.put("INSTALL_ID", appDetails.optString("INSTALLATION_ID", null));
            mobdetails.put(mobapp);
            i = i + 1;
         }

         jSTATUS = PushManager.pushApplication(mobdetails);
      } catch (Exception var6) {
         out.log(Level.WARNING, var6.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var6.getStackTrace()));
      }

      return jSTATUS;
   }

   public static void addTaskAudit(String installationID, String platform, String task) {
      try {
         SelectQuery joinQuery = new SelectQueryImpl(Table.getTable("ADSMPMEnrolledDevices"));
         joinQuery.addSelectColumn(Column.getColumn("ADSMPMEnrolledDevices", "*"));
         joinQuery.addSelectColumn(Column.getColumn("AaaLogin", "*"));
         joinQuery.addJoin(new Join("ADSMPMEnrolledDevices", "AaaLogin", new String[]{"USER_ID"}, new String[]{"LOGIN_ID"}, 2));
         joinQuery.setCriteria(new Criteria(Column.getColumn("ADSMPMEnrolledDevices", "INSTALLATION_ID"), installationID, 0, false));
         DataObject tempDObj = CommonUtil.getPersistence(new boolean[0]).get(joinQuery);
         Iterator<?> userIt = tempDObj.getRows("AaaLogin");
         Iterator<?> deviceIt = tempDObj.getRows("ADSMPMEnrolledDevices");
         if (userIt.hasNext() && deviceIt.hasNext()) {
            Row userRow = (Row)userIt.next();
            Row deviceRow = (Row)deviceIt.next();
            String userName = userRow.get("NAME").toString();
            String domainName = userRow.get("DOMAINNAME").toString();
            String deviceName = deviceRow.get("DEVICE_NAME").toString();
            DataObject auditObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMTaskAuditing", (Criteria)null);
            Row auditRecord = new Row("ADSMPMTaskAuditing");
            auditRecord.set("USER_NAME", userName);
            auditRecord.set("DOMAIN_NAME", domainName);
            auditRecord.set("DEVICE_NAME", deviceName);
            auditRecord.set("PLATFORM", platform);
            auditRecord.set("TASK", task);
            auditRecord.set("STATUS_MESSAGE", "success");
            auditObj.addRow(auditRecord);
            CommonUtil.getPersistence(new boolean[0]).update(auditObj);
         }
      } catch (Exception var14) {
         out.log(Level.WARNING, var14.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var14.getStackTrace()));
      }
   }

   public static JSONObject getDeviceDetails(String uniqueID) throws Exception {
      JSONObject jObj = new JSONObject();

      try {
         Criteria criteria;
         try {
            new Long(uniqueID);
            criteria = new Criteria(Column.getColumn("ADSMPMEnrolledDevices", "DEVICE_ID"), uniqueID, 0);
         } catch (NumberFormatException var6) {
            criteria = new Criteria(Column.getColumn("ADSMPMEnrolledDevices", "INSTALLATION_ID"), uniqueID, 0);
         }

         DataObject dObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMEnrolledDevices", criteria);
         Iterator<?> it = dObj.getRows("ADSMPMEnrolledDevices", criteria);
         if (it.hasNext()) {
            Row r = (Row)it.next();
            jObj.put("PUSH_MAGIC", (String)r.get("PUSH_MAGIC"));
            jObj.put("INSTALLATION_ID", (String)r.get("INSTALLATION_ID"));
            jObj.put("DEVICE_TOKEN", r.get("DEVICE_TOKEN"));
            jObj.put("DEVICE_ID", r.get("DEVICE_ID"));
         }
      } catch (Exception var7) {
         out.log(Level.WARNING, var7.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var7.getStackTrace()));
      }

      return jObj;
   }

   public static JSONObject getConfiguredDevices(Hashtable<String, Object> searchProps, HttpServletRequest request) throws Exception {
      ADSResourceBundle rb = I18N.getInstance().getBundle(request);
      JSONObject jObj = new JSONObject();
      Connection connection = null;
      DataSet dataSet = null;

      try {
         HttpSession session = request.getSession();
         Credential cred = AuthUtil.getUserCredential();
         Long loginId = cred != null ? cred.getLoginId() : 1L;
         SelectQuery sqLink = new SelectQueryImpl(Table.getTable("ADSMPMDeviceVsApp"));
         sqLink.addSelectColumn(Column.getColumn("ADSMPMDeviceVsApp", "*"));
         sqLink.setCriteria((Criteria)null);
         JSONObject deviceListProps = !StrUtil.isEmpty(request.getParameter("DEVICE_LIST_FILTERS"))
            ? new JSONObject(request.getParameter("DEVICE_LIST_FILTERS"))
            : new JSONObject();
         String searchUserName = deviceListProps.optString("USER_NAME");
         Long startDateEnrolled = deviceListProps.optLong("START_DATE_ENROLLED", 0L);
         Long endDateEnrolled = deviceListProps.optLong("END_DATE_ENROLLED", 0L);
         Long startDateInstalled = deviceListProps.optLong("START_DATE_INSTALLED", 0L);
         Long endDateInstalled = deviceListProps.optLong("END_DATE_INSTALLED", 0L);
         String type = deviceListProps.opt("TYPE") != null ? deviceListProps.optString("TYPE", null) : "all";
         String domainName = !StrUtil.isEmpty(request.getParameter("DOMAIN_NAME")) ? request.getParameter("DOMAIN_NAME") : "";
         String platform = rb.getString("ads.configuration.mdm.devices.platform.ios");
         boolean isExternalMDMServer = IOSProfileConfigHandler.isExternalMDMServerConfigured();
         boolean isFilterApplied = false;
         if (!StrUtil.isEmpty(searchUserName)) {
            searchProps.put("SEARCH_USERNAME", searchUserName);
            isFilterApplied = true;
         }

         if (startDateEnrolled > 0L && endDateEnrolled > 0L) {
            searchProps.put("START_DATE_ENROLLED", startDateEnrolled);
            searchProps.put("END_DATE_ENROLLED", endDateEnrolled);
            isFilterApplied = true;
         }

         if (startDateInstalled > 0L && endDateInstalled > 0L) {
            searchProps.put("START_DATE_INSTALLED", startDateInstalled);
            searchProps.put("END_DATE_INSTALLED", endDateInstalled);
            isFilterApplied = true;
         }

         if (isExternalMDMServer) {
            String[] deviceIds = getDeviceIds(null, domainName);
            int nSyncOnLoad = 25;
            boolean isDisenrollmentNeeded = !CommonUtil.getPersistence(new boolean[0]).get("ADSMPMRestrictedDevices", (Criteria)null).isEmpty();
            boolean isStatusRequestNeeded = !isFilterApplied
                  && type.equalsIgnoreCase("all")
                  && !isStatusUpdateThreadRunning
                  && deviceIds.length > 0
                  && request.getParameter("CLEAR") == null
               || isDisenrollmentNeeded;
            if (isStatusRequestNeeded) {
               new String();
               boolean isThreadStartNeeded = false;
               String deviceDetails;
               if (deviceIds.length > nSyncOnLoad) {
                  deviceDetails = getInstallationIDs(Arrays.copyOfRange(deviceIds, 0, nSyncOnLoad));
                  deviceIds = Arrays.copyOfRange(deviceIds, nSyncOnLoad, deviceIds.length);
                  isThreadStartNeeded = true;
               } else {
                  deviceDetails = getInstallationIDs(deviceIds);
               }

               out.log(Level.INFO, "Syncing device and app data from the MDM Server ...");
               PushManager.updateExternalInstallationStatus(deviceDetails);
               if (isThreadStartNeeded) {
                  out.log(Level.INFO, "Going to start MDM datasync thread ...");
                  new DeviceHandler().startStatusThread(getInstallationIDs(deviceIds));
               }
            }
         }

         SelectQuery sqDevices = getSelectQueryForDevices(searchProps);
         DataObject deviceLinkDObj = CommonUtil.getPersistence(new boolean[0]).get(sqLink);
         DataObject appDObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMApplications", (Criteria)null);
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         dataSet = relAPI.executeQuery(sqDevices, connection);
         JSONArray deviceDetailsx = new JSONArray();
         int numofRecords = 0;

         while (dataSet.next()) {
            String deviceName = dataSet.getValue("DEVICE_NAME").toString();
            String deviceid = dataSet.getValue("DEVICE_ID").toString();
            String userName = dataSet.getValue("NAME").toString();
            Long enrolledTime = (Long)dataSet.getValue("ENROLLED_TIME");
            JSONObject oneRecord = new JSONObject();
            Criteria linkCriteria = new Criteria(Column.getColumn("ADSMPMDeviceVsApp", "DEVICE_ID"), deviceid, 0);
            if (type.equalsIgnoreCase("installed")) {
               linkCriteria = linkCriteria.and(
                  new Criteria(
                     new Column("ADSMPMDeviceVsApp", "STATUS"),
                     new String[]{
                        "Managed",
                        "AppAlreadyInstalled",
                        "PromptingForUpdate",
                        "PromptingForUpdateLogin",
                        "PromptingForManagement",
                        "Updating",
                        "UserInstalledApp"
                     },
                     8
                  )
               );
            } else if (type.equalsIgnoreCase("not_installed")) {
               linkCriteria = linkCriteria.and(
                  new Criteria(
                     new Column("ADSMPMDeviceVsApp", "STATUS"),
                     new String[]{
                        "Managed",
                        "AppAlreadyInstalled",
                        "PromptingForUpdate",
                        "PromptingForUpdateLogin",
                        "PromptingForManagement",
                        "Updating",
                        "UserInstalledApp"
                     },
                     9
                  )
               );
            } else if (type.equalsIgnoreCase("uninstalled")) {
               linkCriteria = linkCriteria.and(new Criteria(new Column("ADSMPMDeviceVsApp", "STATUS"), new String[]{"ManagedButUninstalled"}, 8));
            } else if (type.equalsIgnoreCase("queued")) {
               linkCriteria = linkCriteria.and(
                  new Criteria(new Column("ADSMPMDeviceVsApp", "STATUS"), new String[]{"Prompting", "PromptingForLogin", "Installing", "Queued"}, 8)
               );
            } else if (type.equalsIgnoreCase("cancelled")) {
               linkCriteria = linkCriteria.and(
                  new Criteria(new Column("ADSMPMDeviceVsApp", "STATUS"), new String[]{"ManagementRejected", "UpdateRejected", "UserRejected"}, 8)
               );
            } else if (type.equalsIgnoreCase("failure")) {
               linkCriteria = linkCriteria.and(new Criteria(new Column("ADSMPMDeviceVsApp", "STATUS"), new String[]{"Unknown", "Failed"}, 8));
            }

            Iterator<?> deviceLinkIterator = deviceLinkDObj.getRows("ADSMPMDeviceVsApp", linkCriteria);
            if (deviceLinkIterator.hasNext()) {
               oneRecord.put("USER_NAME", userName);
               oneRecord.put("DEVICE_ID", deviceid);
               oneRecord.put("PLATFORM", platform);
               oneRecord.put("DEVICE_NAME", deviceName);
               Row linkRows = (Row)deviceLinkIterator.next();
               String appid = linkRows.get("APP_ID").toString();
               Criteria appsCrit = new Criteria(Column.getColumn("ADSMPMApplications", "APP_ID"), appid, 0);
               Iterator<?> appsIterator = appDObj.getRows("ADSMPMApplications", appsCrit);
               if (appsIterator.hasNext()) {
                  Row appsRow = (Row)appsIterator.next();
                  oneRecord.put("APP_ICON_URL", appsRow.get("APP_ICON_URL").toString());
                  oneRecord.put("APP_NAME", "ManageEngine ADSelfServicePlus");
               }

               String i18nstr = "ads.configuration.mdm.devices.installation_status." + linkRows.get("STATUS").toString().toLowerCase();
               String lastSyncedTime = linkRows.get("LAST_MODIFIED_TIME").toString();
               oneRecord.put("APP_STATUS", i18nstr);
               oneRecord.put(
                  "SYNCED_TIME",
                  rb.getString("ads.configuration.mdm.devices.last_synced")
                     + " "
                     + getTimeinCustomFormat(Long.valueOf(linkRows.get("LAST_SYNCED_TIME").toString()), request)
               );
               oneRecord.put("INSTALLATION_TIME", lastSyncedTime.equals("0") ? "0" : getTimeinCustomFormat(Long.valueOf(lastSyncedTime), request));
               oneRecord.put("ENROLLED_TIME", enrolledTime != null ? getTimeinCustomFormat(enrolledTime, request) : "-");
               deviceDetailsx.put(oneRecord);
               numofRecords++;
            } else if (type.equalsIgnoreCase("all")) {
               oneRecord.put("DEVICE_ID", deviceid);
               oneRecord.put("PLATFORM", platform);
               oneRecord.put("DEVICE_NAME", deviceName);
               oneRecord.put("USER_NAME", userName);
               oneRecord.put("ENROLLED_TIME", enrolledTime != null ? getTimeinCustomFormat(enrolledTime, request) : "-");
               deviceDetailsx.put(oneRecord);
               numofRecords++;
            }
         }

         jObj.put("DEVICE_LIST", deviceDetailsx);
         int totalRecords = getRecordCount(sqDevices, "ADSMPMEnrolledDevices");
         setRequestAttributes(searchProps, numofRecords, totalRecords, jObj);
      } catch (Exception var48) {
         var48.printStackTrace();
      } finally {
         try {
            if (dataSet != null) {
               dataSet.close();
            }

            if (connection != null) {
               connection.close();
            }
         } catch (Exception var47) {
            var47.printStackTrace();
         }
      }

      return jObj;
   }

   private static SelectQuery getSelectQueryForDevices(Hashtable<?, ?> searchCriteria) {
      try {
         String domainUserTable = getDomainUserTableName((String)searchCriteria.get("DOMAIN_NAME"));
         int startIndex = Integer.parseInt(searchCriteria.get("START_INDEX").toString());
         int numOfObjects = Integer.parseInt(searchCriteria.get("NUM_OF_OBJECTS").toString());
         String[] samNames = new String[0];
         boolean isOUFilterApplied = false;
         if (searchCriteria.get("OU_LIST") != null || searchCriteria.get("GROUP_LIST") != null) {
            isOUFilterApplied = true;
            Hashtable queryData = new Hashtable();
            queryData.put("DOMAIN_NAME", (String)searchCriteria.get("DOMAIN_NAME"));
            if (searchCriteria.get("OU_LIST") != null) {
               queryData.put("OU_LIST", (ArrayList)searchCriteria.get("OU_LIST"));
            }

            if (searchCriteria.get("GROUP_LIST") != null) {
               queryData.put("GROUP_GUID_LIST", (ArrayList)searchCriteria.get("GROUP_LIST"));
            }

            queryData.put("START_INDEX", -1);
            queryData.put("NUM_OF_OBJECTS", -1);
            ArrayList<Properties> userList = getMDMDSInstance().getUsersList(queryData);
            if (userList != null && userList.size() > 0) {
               samNames = new String[userList.size()];
               int i = 0;

               for (Properties p : userList) {
                  String samName = p.getProperty("SAM_ACCOUNT_NAME");
                  samNames[i++] = samName;
               }
            }
         }

         SelectQuery sqUsers = new SelectQueryImpl(Table.getTable("ADSMPMEnrolledDevices"));
         sqUsers.addSelectColumn(Column.getColumn("AaaLogin", "NAME"));
         sqUsers.addSelectColumn(Column.getColumn("ADSMPMEnrolledDevices", "*"));
         sqUsers.addJoin(new Join("ADSMPMEnrolledDevices", "AaaLogin", new String[]{"USER_ID"}, new String[]{"LOGIN_ID"}, 1));
         sqUsers.addJoin(new Join("ADSMPMEnrolledDevices", "ADSMPMDeviceVsApp", new String[]{"DEVICE_ID"}, new String[]{"DEVICE_ID"}, 1));
         sqUsers.addJoin(new Join("AaaLogin", domainUserTable, new String[]{"NAME"}, new String[]{"SAM_ACCOUNT_NAME"}, 2));
         sqUsers.setCriteria(new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), searchCriteria.get("DOMAIN_NAME").toString(), 0, false));
         if (isOUFilterApplied) {
            sqUsers.setCriteria(sqUsers.getCriteria().and(new Criteria(Column.getColumn("AaaLogin", "NAME"), samNames, 8, false)));
         }

         if (searchCriteria.containsKey("SEARCH_STRING")) {
            sqUsers.setCriteria(
               sqUsers.getCriteria()
                  .and(
                     new Criteria(
                        Column.getColumn("ADSMPMEnrolledDevices", "DEVICE_NAME"), "*" + searchCriteria.get("SEARCH_STRING").toString() + "*", 2, false
                     )
                  )
            );
         }

         if (searchCriteria.containsKey("SEARCH_USERNAME")) {
            sqUsers.setCriteria(
               sqUsers.getCriteria()
                  .and(new Criteria(Column.getColumn("AaaLogin", "NAME"), "*" + searchCriteria.get("SEARCH_USERNAME").toString() + "*", 2, false))
            );
         }

         if (searchCriteria.containsKey("START_DATE_ENROLLED") && searchCriteria.containsKey("END_DATE_ENROLLED")) {
            Long startTime = convertUTCToLocal((Long)searchCriteria.get("START_DATE_ENROLLED"));
            Long endTime = convertUTCToLocal((Long)searchCriteria.get("END_DATE_ENROLLED"));
            sqUsers.setCriteria(
               sqUsers.getCriteria().and(new Criteria(new Column("ADSMPMEnrolledDevices", "ENROLLED_TIME"), new Long[]{startTime, endTime}, 14))
            );
         }

         if (searchCriteria.containsKey("START_DATE_INSTALLED") && searchCriteria.containsKey("END_DATE_INSTALLED")) {
            Long startTime = convertUTCToLocal((Long)searchCriteria.get("START_DATE_INSTALLED"));
            Long endTime = convertUTCToLocal((Long)searchCriteria.get("END_DATE_INSTALLED"));
            sqUsers.setCriteria(
               sqUsers.getCriteria().and(new Criteria(new Column("ADSMPMDeviceVsApp", "LAST_MODIFIED_TIME"), new Long[]{startTime, endTime}, 14))
            );
         }

         if (searchCriteria.containsKey("SORT_COLUMN")) {
            String SortCol = searchCriteria.get("SORT_COLUMN").toString();
            boolean isAsc = searchCriteria.containsKey("ASCENDING") ? searchCriteria.get("ASCENDING").toString().equalsIgnoreCase("true") : true;
            sqUsers.addSortColumn(
               new SortColumn(
                  SortCol.equalsIgnoreCase("device_name")
                     ? "ADSMPMEnrolledDevices"
                     : (SortCol.equalsIgnoreCase("SAM_ACCOUNT_NAME") ? domainUserTable : "AaaLogin"),
                  SortCol,
                  isAsc
               )
            );
         }

         sqUsers.setRange(new Range(startIndex, numOfObjects));
         sqUsers.addSortColumn(new SortColumn("ADSMPMEnrolledDevices", "DEVICE_ID", true));
         return sqUsers;
      } catch (Exception var12) {
         out.log(Level.WARNING, var12.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var12.getStackTrace()));
         return null;
      }
   }

   public static String getDomainGroupTableName(String domainName) throws Exception {
      return getDomainTableName(domainName) + "_Groups";
   }

   public static String getDomainTableName(String domainName) throws Exception {
      String sidTableName = domainName.toUpperCase();
      StringBuffer buf = new StringBuffer();

      for (int i = 0; i < sidTableName.length(); i++) {
         if (sidTableName.charAt(i) != '-' && sidTableName.charAt(i) != '.') {
            buf.append(sidTableName.charAt(i));
         } else {
            buf.append("_");
         }
      }

      return DBUtil.getValidDBObjectName(buf.toString());
   }

   public static String getDomainUserTableName(String domainName) throws Exception {
      return getDomainTableName(domainName) + "_Users";
   }

   private static void setRequestAttributes(Hashtable searchProps, int actualCount, int totalRecords, JSONObject responseObj) {
      try {
         int startIndex = (Integer)searchProps.get("START_INDEX");
         int toIndex = startIndex - 1 + actualCount;
         if (toIndex < 0) {
            toIndex = 0;
         }

         responseObj.put("TOTAL_RECORDS", totalRecords);
         responseObj.put("RECORDS_PER_PAGE", searchProps.get("NUM_OF_OBJECTS"));
         responseObj.put("FROM_INDEX", startIndex);
         responseObj.put("TO_INDEX", toIndex);
      } catch (Exception var6) {
         out.log(Level.WARNING, var6.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var6.getStackTrace()));
      }
   }

   public static JSONObject getAllUserDetails(Hashtable searchProps, HttpServletRequest request) {
      JSONObject tobeReturned = new JSONObject();
      Connection connection = null;
      DataSet dataSet = null;

      JSONObject usersArray;
      try {
         RelationalAPI relAPI = RelationalAPI.getInstance();
         connection = relAPI.getConnection();
         HttpSession session = request.getSession();
         Credential cred = AuthUtil.getUserCredential();
         Long loginId = cred != null ? cred.getLoginId() : 1L;
         JSONObject userListProps = !StrUtil.isEmpty(request.getParameter("USER_LIST_FILTERS"))
            ? new JSONObject(request.getParameter("USER_LIST_FILTERS"))
            : new JSONObject();
         SelectQuery sq = getSQForMPMUsers(searchProps, userListProps);
         if (sq != null) {
            sq.addSelectColumn(Column.getColumn("ADSMPMNotifiedUsers", "NOTIFIED_TIME", "NOTIFIED_TIME"));
            sq.addSelectColumn(Column.getColumn("ADSMPMNotifiedUsers", "STATUS_MESSAGE", "STATUS_MESSAGE"));
            dataSet = relAPI.executeQuery(sq, connection);
            JSONArray usersArrayx = new JSONArray();
            int userCount = populateUserDetails(usersArrayx, dataSet, (String)searchProps.get("DOMAIN_NAME"), request, userListProps.optString("USERS_TYPE"));
            int totalRecords = getOuAndGroupsUsersCount(searchProps, userListProps);
            setRequestAttributes(searchProps, userCount, totalRecords, tobeReturned);
            tobeReturned.put("USER_LIST", usersArrayx);
            return tobeReturned;
         }

         usersArray = tobeReturned;
      } catch (Exception var23) {
         out.log(Level.WARNING, Arrays.toString((Object[])var23.getStackTrace()));
         return tobeReturned;
      } finally {
         try {
            if (dataSet != null) {
               dataSet.close();
            }

            if (connection != null) {
               connection.close();
            }
         } catch (Exception var22) {
            out.log(Level.WARNING, var22.toString());
            out.log(Level.WARNING, Arrays.toString((Object[])var22.getStackTrace()));
         }
      }

      return usersArray;
   }

   private static SelectQuery getSQForMPMUsers(Hashtable searchProps, JSONObject userListProps) {
      try {
         String domainName = (String)searchProps.get("DOMAIN_NAME");
         String domainUserTable = getDomainUserTableName(domainName);
         if (searchProps.get("GROUP_LIST") != null) {
            searchProps.put("GROUP_GUID_LIST", searchProps.get("GROUP_LIST"));
         }

         SelectQuery sq = getSQForUsers(searchProps);
         setConfiguredDevicesFilter(domainName, userListProps.optString("USERS_TYPE"), sq);
         Join join = new Join(
            Table.getTable(domainUserTable), Table.getTable("ADSMPMNotifiedUsers"), new String[]{"OBJECT_GUID"}, new String[]{"OBJECT_GUID"}, 1
         );
         sq.addJoin(join);
         Criteria notifyCri = null;
         String type = userListProps.opt("TYPE") != null ? userListProps.optString("TYPE", null) : "all";
         if (type.equalsIgnoreCase("notified")) {
            notifyCri = new Criteria(
               new Column("ADSMPMNotifiedUsers", "STATUS_MESSAGE"),
               new String[]{"ads.configuration.mdm.users.notified", "ads.configuration.mdm.users.otp_expired", "ads.configuration.mdm.users.max_limit_reached"},
               8
            );
         } else if (type.equalsIgnoreCase("not_notified")) {
            notifyCri = new Criteria(new Column("ADSMPMNotifiedUsers", "OBJECT_GUID"), null, 0);
         } else if (type.equalsIgnoreCase("failure")) {
            notifyCri = new Criteria(
               new Column("ADSMPMNotifiedUsers", "STATUS_MESSAGE"),
               new String[]{"ads.configuration.mdm.users.notified", "ads.configuration.mdm.users.otp_expired", "ads.configuration.mdm.users.max_limit_reached"},
               9
            );
         } else if (type.equalsIgnoreCase("otp_expired")) {
            notifyCri = new Criteria(new Column("ADSMPMNotifiedUsers", "STATUS_MESSAGE"), "ads.configuration.mdm.users.otp_expired", 0);
         } else if (type.equalsIgnoreCase("max_limit_reached")) {
            notifyCri = new Criteria(new Column("ADSMPMNotifiedUsers", "STATUS_MESSAGE"), "ads.configuration.mdm.users.max_limit_reached", 0);
         }

         if (notifyCri != null) {
            sq.setCriteria(sq.getCriteria() == null ? notifyCri : sq.getCriteria().and(notifyCri));
         }

         Criteria emailCriteria = null;
         String emailId = userListProps.optString("EMAIL_ID");
         if (!StrUtil.isEmpty(emailId)) {
            emailCriteria = new Criteria(new Column(domainUserTable, "E_MAIL"), "*" + emailId + "*", 12, false);
         }

         if (emailCriteria != null) {
            sq.setCriteria(sq.getCriteria() == null ? emailCriteria : sq.getCriteria().and(emailCriteria));
         }

         Long startTime = convertUTCToLocal(userListProps.optLong("START_DATE", 0L));
         Long endTime = convertUTCToLocal(userListProps.optLong("END_DATE", 0L));
         Criteria dateBetweenCriteria = null;
         if (startTime > 0L && endTime > 0L) {
            dateBetweenCriteria = new Criteria(new Column("ADSMPMNotifiedUsers", "NOTIFIED_TIME"), new Long[]{startTime, endTime}, 14);
         }

         if (dateBetweenCriteria != null) {
            sq.setCriteria(sq.getCriteria() == null ? dateBetweenCriteria : sq.getCriteria().and(dateBetweenCriteria));
         }

         return sq;
      } catch (Exception var13) {
         out.log(Level.WARNING, var13.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var13.getStackTrace()));
         return null;
      }
   }

   public static String getTimeinCustomFormat(Long time, HttpServletRequest request) {
      try {
         return getMDMDSInstance().getTimeinCustomFormat(time, request);
      } catch (Exception var3) {
         out.log(Level.WARNING, Arrays.toString((Object[])var3.getStackTrace()));
         return "-";
      }
   }

   private static SelectQuery getSQForUsers(Hashtable searchProps) {
      try {
         return getMDMDSInstance().getSQForUsers(searchProps);
      } catch (Exception var2) {
         out.log(Level.WARNING, var2.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var2.getStackTrace()));
         return null;
      }
   }

   public static void setConfiguredDevicesFilter(String domainName, String type, SelectQuery sq) throws Exception {
      if (type != null && !type.equalsIgnoreCase("all")) {
         ArrayList<String> configuredUsers = getConfiguredUsers(domainName);
         String[] configuredUsersArr = new String[configuredUsers.size()];
         configuredUsers.toArray(configuredUsersArr);
         Criteria crit = new Criteria(Column.getColumn(getDomainUserTableName(domainName), "SAM_ACCOUNT_NAME"), configuredUsersArr, 9);
         if (type.equalsIgnoreCase("configured")) {
            crit = new Criteria(Column.getColumn(getDomainUserTableName(domainName), "SAM_ACCOUNT_NAME"), configuredUsersArr, 8);
         }

         sq.setCriteria(sq.getCriteria() != null ? sq.getCriteria().and(crit) : crit);
      }
   }

   private static int populateUserDetails(JSONArray usersArray, DataSet dataSet, String domainName, HttpServletRequest request, String usersType) {
      int userCount = 0;
      Boolean notifyAll = "true".equals(CommonUtil.getProductParamValue("NOTIFY_SECONDARY"));

      try {
         usersType = !StrUtil.isEmpty(usersType) ? usersType : "all";
         ArrayList<String> configuredUsers = null;
         if (usersType.equalsIgnoreCase("all")) {
            configuredUsers = getConfiguredUsers(domainName);
         }

         while (dataSet.next()) {
            JSONObject returnJSON = new JSONObject();
            String samAccName = (String)dataSet.getValue(1);
            returnJSON.put("OBJECT_GUID", (String)dataSet.getValue(3));
            returnJSON.put("USER_NAME", samAccName);
            String email = dataSet.getValue(2) == null ? "-" : (String)dataSet.getValue(2);
            String[] mailIds = email.split(",");
            if (!notifyAll) {
               email = DeviceEnrollHandler.getFirstValidMailID(mailIds);
               mailIds = email.split(",");
            }

            Set<String> emailSet = new LinkedHashSet<>();

            for (String s : mailIds) {
               emailSet.add(s);
            }

            email = "";

            for (String s : emailSet) {
               if (!email.equals("")) {
                  email = email + ",";
               }

               email = email + s;
            }

            returnJSON.put("E_MAIL", email);
            returnJSON.put("DOMAIN_NAME", domainName);
            String configStatus = "ads.configuration.mdm.users.not_configured";
            if (configuredUsers != null && configuredUsers.size() > 0) {
               configStatus = configuredUsers.contains(samAccName) ? "ads.configuration.mdm.users.configured" : configStatus;
            } else {
               configStatus = usersType.equalsIgnoreCase("configured") ? "ads.configuration.mdm.users.configured" : configStatus;
            }

            returnJSON.put("USER_CONFIG_STATUS", configStatus);

            try {
               if (dataSet.getValue(4) != null) {
                  returnJSON.put("STATUS", dataSet.getValue(5));
                  returnJSON.put("LAST_NOTIFIED", getTimeinCustomFormat(Long.valueOf(dataSet.getValue(4).toString()), request));
               } else {
                  returnJSON.put("STATUS", "-");
                  returnJSON.put("LAST_NOTIFIED", "-");
               }
            } catch (Exception var17) {
               returnJSON.put("STATUS", "-");
               returnJSON.put("LAST_NOTIFIED", "-");
            }

            usersArray.put(returnJSON);
            userCount++;
         }
      } catch (Exception var18) {
         out.log(Level.INFO, "Exception occured while populating user details " + var18.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var18.getStackTrace()));
      }

      return userCount;
   }

   private static int getOuAndGroupsUsersCount(Hashtable searchProps, JSONObject userListProps) {
      int result = 0;
      Connection connection = null;
      DataSet dataSet = null;
      RelationalAPI relAPI = RelationalAPI.getInstance();

      try {
         connection = relAPI.getConnection();
         String domainUserTable = getDomainUserTableName((String)searchProps.get("DOMAIN_NAME"));
         searchProps.put("IS_COUNT_QUERY", true);
         SelectQuery sq = getSQForMPMUsers(searchProps, userListProps);
         dataSet = relAPI.executeQuery(sq, connection);

         while (dataSet.next()) {
            result = Integer.valueOf(dataSet.getValue(1).toString());
         }
      } catch (Exception var16) {
         out.log(Level.INFO, "Exception occured at getOuandGroupUsersCount " + var16.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var16.getStackTrace()));
      } finally {
         try {
            dataSet.close();
            connection.close();
         } catch (Exception var15) {
            out.log(Level.INFO, "SQLException occured at getOuandGroupUsersCount " + var15.toString());
            out.log(Level.WARNING, Arrays.toString((Object[])var15.getStackTrace()));
         }
      }

      return result;
   }

   public static Hashtable<String, Object> getSearchParams(HttpServletRequest request) {
      Hashtable<String, Object> searchParams = new Hashtable<>();

      try {
         HttpSession session = request.getSession();
         String domainName = request.getParameter("DOMAIN_NAME");
         if (domainName == null || domainName.length() == 0) {
            domainName = getMDMDSInstance().getDefaultDomainName();
         }

         searchParams.put("DOMAIN_NAME", domainName);
         String selectedElements = request.getParameter("SELECTED_OBJECTS");
         if (!StrUtil.isEmpty(selectedElements)) {
            JSONObject storeSelElem = new JSONObject(selectedElements);
            JSONArray ouArray = storeSelElem.optJSONArray("SELECTED_OUS");
            JSONArray grpArray = storeSelElem.optJSONArray("SELECTED_GROUPS");
            boolean wholeDomainSelected = false;
            if (ouArray != null) {
               ArrayList<String> ouDNs = new ArrayList<>();

               for (int i = 0; i < ouArray.length(); i++) {
                  String ou = ouArray.optString(i, null);
                  ou = ou.replaceAll("%(?![0-9a-fA-F]{2})", "%25").replaceAll("\\+", "%2B");
                  String ouDN = URLDecoder.decode(ou, "UTF-8");
                  if (ouDN != null) {
                     ouDNs.add(ouDN);
                  }
               }

               searchParams.put("OU_LIST", ouDNs);
               if (ouArray.length() > 0 && ouDNs.size() == 0) {
                  wholeDomainSelected = true;
               }
            }

            if (!wholeDomainSelected && grpArray != null) {
               ArrayList<String> grpGuids = new ArrayList<>();

               for (int ix = 0; ix < grpArray.length(); ix++) {
                  String grpGuid = grpArray.optString(ix, null);
                  if (grpGuid != null) {
                     grpGuids.add(URLDecoder.decode(grpGuid, "UTF-8"));
                  }
               }

               searchParams.put("GROUP_LIST", grpGuids);
            }
         }

         if (!StrUtil.isEmpty(request.getParameter("SEARCH_STRING"))) {
            searchParams.put("SEARCH_STRING", request.getParameter("SEARCH_STRING"));
         }

         if (!StrUtil.isEmpty(request.getParameter("SORT_COLUMN"))) {
            searchParams.put("SORT_COLUMN", request.getParameter("SORT_COLUMN"));
         }

         if (!StrUtil.isEmpty(request.getParameter("IS_ASCENDING")) && !Boolean.parseBoolean(request.getParameter("IS_ASCENDING"))) {
            searchParams.put("ASCENDING", false);
         }

         searchParams.put("START_INDEX", !StrUtil.isEmpty(request.getParameter("FROM_INDEX")) ? Integer.parseInt(request.getParameter("FROM_INDEX")) : 1);
         searchParams.put("NUM_OF_OBJECTS", !StrUtil.isEmpty(request.getParameter("RANGE")) ? Integer.parseInt(request.getParameter("RANGE")) : 50);
         searchParams.put("SELECT_COLUMNS", new String[]{"E_MAIL", "OBJECT_GUID"});
         searchParams.put("DISTINCT_COLUMN", "SAM_ACCOUNT_NAME");
      } catch (Exception var13) {
         out.log(Level.WARNING, var13.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var13.getStackTrace()));
      }

      return searchParams;
   }

   public static JSONArray getUserDetails(String[] userGuids, String domainName) {
      JSONArray usrArr = new JSONArray();

      try {
         Boolean notifyAll = "true".equals(CommonUtil.getProductParamValue("NOTIFY_SECONDARY"));
         String domainTableName = getDomainUserTableName(domainName);
         SelectQuery sq = new SelectQueryImpl(Table.getTable(domainTableName));
         sq.addSelectColumn(Column.getColumn(domainTableName, "*"));
         sq.setCriteria(new Criteria(Column.getColumn(domainTableName, "OBJECT_GUID"), userGuids, 8));
         DataObject usersDO = CommonUtil.getPersistence(new boolean[0]).get(sq);
         Iterator usrIterator = usersDO.getRows(domainTableName);

         while (usrIterator.hasNext()) {
            Row usrRow = (Row)usrIterator.next();
            String samAccountName = (String)usrRow.get("SAM_ACCOUNT_NAME");
            String email = (String)usrRow.get("E_MAIL");
            if (!StrUtil.isEmpty(email)) {
               String[] emailArray = email.split(",");
               Set<String> emailSet = new LinkedHashSet<>();

               for (String s : emailArray) {
                  emailSet.add(s);
               }

               email = "";

               for (String s : emailSet) {
                  if (!email.equals("")) {
                     email = email + ",";
                  }

                  email = email + s;
               }

               JSONObject usrObj = new JSONObject();
               usrObj.put("USER_NAME", samAccountName);
               usrObj.put("OBJECT_GUID", (String)usrRow.get("OBJECT_GUID"));
               usrObj.put("DOMAIN_NAME", domainName);
               usrObj.put("E_MAIL", email);
               usrArr.put(usrObj);
            }
         }
      } catch (Exception var17) {
         out.log(Level.WARNING, var17.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var17.getStackTrace()));
      }

      return usrArr;
   }

   public static boolean isUserNotified(String loginName, String domainName, HttpServletRequest request) {
      boolean userNotified = false;

      try {
         ADSResourceBundle rb = I18N.getInstance().getBundle(request);
         Criteria cri = new Criteria(new Column("ADSMPMNotifiedUsers", "USER_NAME"), loginName, 0);
         cri = cri.and(new Criteria(new Column("ADSMPMNotifiedUsers", "DOMAIN_NAME"), domainName, 0));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMNotifiedUsers", cri);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMPMNotifiedUsers");
            String status = (String)row.get("STATUS_MESSAGE");
            if (status.equals("ads.configuration.mdm.users.notified")) {
               userNotified = true;
            }
         }
      } catch (Exception var9) {
         out.log(Level.WARNING, var9.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var9.getStackTrace()));
      }

      return userNotified;
   }

   public static String getExternalMDMToken(String loginName, String domainName) {
      String mdmUserToken = null;

      try {
         Criteria cri = new Criteria(new Column("ADSMPMNotifiedUsers", "USER_NAME"), loginName, 0);
         cri = cri.and(new Criteria(new Column("ADSMPMNotifiedUsers", "DOMAIN_NAME"), domainName, 0));
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMNotifiedUsers", cri);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMPMNotifiedUsers");
            mdmUserToken = (String)row.get("EXTERNAL_USER_TOKEN");
         }
      } catch (Exception var6) {
         out.log(Level.WARNING, var6.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var6.getStackTrace()));
      }

      return mdmUserToken;
   }

   public static JSONObject getUserTokens(String[] userGuids, JSONObject mpmUserList) {
      try {
         JSONObject tokenMapping = new JSONObject();
         Criteria cri = new Criteria(Column.getColumn("ADSMPMNotifiedUsers", "OBJECT_GUID"), userGuids, 8);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMNotifiedUsers", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("ADSMPMNotifiedUsers");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               String usrGuid = (String)row.get("OBJECT_GUID");
               String extToken = (String)row.get("EXTERNAL_USER_TOKEN");
               tokenMapping.put(usrGuid, extToken);
            }
         }

         JSONArray mdmUserList = (JSONArray)mpmUserList.get("MDM_USER_LIST");
         JSONArray userList = new JSONArray();
         JSONObject guidUserKeyMapping = new JSONObject();

         for (int i = 0; i < mdmUserList.length(); i++) {
            String guid = (String)mdmUserList.get(i);
            String token = (String)tokenMapping.opt(guid);
            token = token != null ? token : "";
            String newUserKey = UUID.randomUUID().toString();
            guidUserKeyMapping.put(guid, newUserKey);
            JSONObject currentUser = new JSONObject();
            currentUser.put("USER_GUID", newUserKey);
            currentUser.put("USER_TOKEN", token);
            userList.put(currentUser);
         }

         JSONObject mpmList = new JSONObject();
         mpmList.put("MDM_USER_LIST", userList);
         mpmList.put("GUID_USERKEY_MAP", guidUserKeyMapping);
         return mpmList;
      } catch (Exception var13) {
         out.log(Level.WARNING, var13.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var13.getStackTrace()));
         return null;
      }
   }

   public static boolean isEnrolledDevice(String installationID) {
      boolean isDeviceEnrolled = false;

      try {
         Criteria cri = new Criteria(new Column("ADSMPMEnrolledDevices", "INSTALLATION_ID"), installationID, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMEnrolledDevices", cri);
         if (!dataObject.isEmpty()) {
            isDeviceEnrolled = true;
         }

         out.log(Level.INFO, "Device enroll status - " + isDeviceEnrolled);
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return isDeviceEnrolled;
   }

   public static Long addExternalEnrolledUsers(JSONObject userProps) {
      Long loginId = null;

      try {
         String deviceName = (String)userProps.get("DEVICE_NAME");
         String installationID = (String)userProps.get("INSTALLATION_ID");
         String userToken = (String)userProps.get("USER_TOKEN");
         Long enrolledTime = (Long)userProps.get("LAST_ENROLLED_TIME");
         Criteria cri = new Criteria(new Column("ADSMPMNotifiedUsers", "EXTERNAL_USER_TOKEN"), userToken, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMNotifiedUsers", cri);
         String userName = null;
         String domainName = null;
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMPMNotifiedUsers");
            userName = (String)row.get("USER_NAME");
            domainName = (String)row.get("DOMAIN_NAME");
         }

         cri = new Criteria(new Column("AaaLogin", "NAME"), userName, 0);
         cri = cri.and(new Criteria(new Column("AaaLogin", "DOMAINNAME"), domainName, 0));
         dataObject = CommonUtil.getPersistence(new boolean[0]).get("AaaLogin", cri);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("AaaLogin");
            loginId = (Long)row.get("LOGIN_ID");
            Criteria devCrit = new Criteria(Column.getColumn("ADSMPMEnrolledDevices", "INSTALLATION_ID"), installationID, 0);
            DataObject deviceDObj = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMEnrolledDevices", devCrit);
            Iterator<?> it2 = deviceDObj.getRows("ADSMPMEnrolledDevices");
            if (it2.hasNext()) {
               Row updateRow = deviceDObj.getFirstRow("ADSMPMEnrolledDevices");
               updateRow.set("DEVICE_NAME", deviceName);
               updateRow.set("INSTALLATION_ID", installationID);
               updateRow.set("ENROLLED_TIME", enrolledTime);
               deviceDObj.updateRow(updateRow);
            } else {
               row = new Row("ADSMPMEnrolledDevices");
               row.set("USER_ID", loginId);
               row.set("DEVICE_NAME", deviceName);
               row.set("INSTALLATION_ID", installationID);
               row.set("PUSH_MAGIC", "Dummy");
               row.set("DEVICE_TOKEN", "Dummy");
               row.set("ENROLLED_TIME", enrolledTime);
               deviceDObj.addRow(row);
            }

            CommonUtil.getPersistence(new boolean[0]).update(deviceDObj);
         }
      } catch (Exception var15) {
         out.log(Level.WARNING, var15.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var15.getStackTrace()));
      }

      return loginId;
   }

   public static Long addExternalInstallationStatus(JSONObject user) {
      Long deviceId = null;

      try {
         String installationID = (String)user.get("USER_TOKEN");
         Criteria cri = new Criteria(new Column("ADSMPMEnrolledDevices", "INSTALLATION_ID"), installationID, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMEnrolledDevices", cri);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMPMEnrolledDevices");
            deviceId = (Long)row.get("DEVICE_ID");
         }

         cri = new Criteria(new Column("ADSMPMDeviceVsApp", "DEVICE_ID"), deviceId, 0);
         dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMDeviceVsApp", cri);
         Row row = new Row("ADSMPMDeviceVsApp");
         row.set("STATUS", (String)user.get("STATUS_MESSAGE"));
         row.set("DEVICE_ID", deviceId);
         row.set("LAST_SYNCED_TIME", System.currentTimeMillis());
         row.set("LAST_MODIFIED_TIME", (Long)user.get("LAST_INSTALL_TIME"));
         if (!dataObject.isEmpty()) {
            Row r = dataObject.getFirstRow("ADSMPMDeviceVsApp");
            row.set("APP_ID", r.get("APP_ID"));
            dataObject.updateRow(row);
         } else {
            row.set("APP_ID", 1L);
            dataObject.addRow(row);
         }

         CommonUtil.getPersistence(new boolean[0]).update(dataObject);
      } catch (Exception var7) {
         out.log(Level.WARNING, var7.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var7.getStackTrace()));
      }

      return deviceId;
   }

   public static void updateProfileCount(Long usedProfileCount, Long maxProfileCount) {
      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMPMProperties");
            row.set("PROFILES_INSTALLED", usedProfileCount);
            row.set("MAX_PROFILE_COUNT", maxProfileCount);
            dataObject.updateRow(row);
            CommonUtil.getPersistence(new boolean[0]).update(dataObject);
         }
      } catch (Exception var4) {
         out.log(Level.WARNING, var4.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var4.getStackTrace()));
      }
   }

   public static JSONObject getExternalMDMUsageCount() {
      JSONObject profileCountDetails = new JSONObject();

      try {
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMProperties", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMPMProperties");
            Long usedProfileCount = row.get("PROFILES_INSTALLED") != null ? (Long)row.get("PROFILES_INSTALLED") : 0L;
            Long maxProfileCount = row.get("MAX_PROFILE_COUNT") != null ? (Long)row.get("MAX_PROFILE_COUNT") : 10L;
            profileCountDetails.put("PROFILES_INSTALLED", usedProfileCount);
            profileCountDetails.put("MAX_PROFILE_COUNT", maxProfileCount);
         }
      } catch (Exception var5) {
         out.log(Level.WARNING, var5.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var5.getStackTrace()));
      }

      return profileCountDetails;
   }

   public static String getInstallationIDs(String[] deviceIDs) {
      String installationIds = null;

      try {
         StringBuilder sb = new StringBuilder();
         Criteria cri = new Criteria(new Column("ADSMPMEnrolledDevices", "DEVICE_ID"), deviceIDs, 8);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMEnrolledDevices", cri);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("ADSMPMEnrolledDevices");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               String instID = (String)row.get("INSTALLATION_ID");
               sb.append(instID);
               sb.append(",");
            }
         }

         installationIds = sb.toString();
      } catch (Exception var8) {
         out.log(Level.WARNING, var8.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var8.getStackTrace()));
      }

      return installationIds;
   }

   public static String[] getDeviceIds(String[] userNames, String domainName) {
      String[] deviceIds = new String[0];

      try {
         SelectQuery sq = new SelectQueryImpl(Table.getTable("AaaLogin"));
         sq.addSelectColumn(Column.getColumn("ADSMPMEnrolledDevices", "*"));
         Criteria crit = new Criteria(Column.getColumn("AaaLogin", "DOMAINNAME"), domainName, 0);
         if (userNames != null) {
            crit = crit.and(new Criteria(Column.getColumn("AaaLogin", "NAME"), userNames, 8));
         }

         sq.setCriteria(crit);
         sq.addJoin(new Join("AaaLogin", "ADSMPMEnrolledDevices", new String[]{"LOGIN_ID"}, new String[]{"USER_ID"}, 2));
         DataObject linkObj = CommonUtil.getPersistence(new boolean[0]).get(sq);
         Iterator it = linkObj.getRows("ADSMPMEnrolledDevices");
         ArrayList<String> arrList = new ArrayList<>();

         while (it.hasNext()) {
            arrList.add(((Long)((Row)it.next()).get("DEVICE_ID")).toString());
         }

         deviceIds = new String[arrList.size()];
         arrList.toArray(deviceIds);
      } catch (Exception var8) {
         out.log(Level.WARNING, var8.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var8.getStackTrace()));
      }

      return deviceIds;
   }

   public static void addNotificationAudit(JSONObject notifRes, String mdmUserToken) {
      try {
         String status = (String)notifRes.get("status");
         String reason = (String)notifRes.get("reason");
         Criteria cri = new Criteria(new Column("ADSMPMNotifiedUsers", "EXTERNAL_USER_TOKEN"), mdmUserToken, 0);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMNotifiedUsers", cri);
         if (!dataObject.isEmpty()) {
            Row row = dataObject.getFirstRow("ADSMPMNotifiedUsers");
            row.set("STATUS_MESSAGE", reason);
            dataObject.updateRow(row);
            CommonUtil.getPersistence(new boolean[0]).update(dataObject);
         }
      } catch (Exception var7) {
         out.log(Level.WARNING, var7.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var7.getStackTrace()));
      }
   }

   public static synchronized void handleStatusResponse(JSONObject mpmServerResponse) {
      try {
         JSONArray disnerolledUsers = (JSONArray)mpmServerResponse.opt("DISENROLLED_USERS");
         if (disnerolledUsers != null) {
            String[] disenrollIds = new String[disnerolledUsers.length()];

            for (int i = 0; i < disnerolledUsers.length(); i++) {
               String installationId = (String)disnerolledUsers.get(i);
               removeDeviceFromDB(new JSONObject(), installationId);
               disenrollIds[i] = installationId;
            }
         }

         JSONObject enrollmentStatus = (JSONObject)mpmServerResponse.opt("ENROLLMENT_STATUS");
         if (enrollmentStatus != null) {
            JSONArray orgEnrollmentStatus = (JSONArray)enrollmentStatus.opt("ORG_ENROLLMENT_STATUS");
            Long[] addedUsers = new Long[1];
            if (orgEnrollmentStatus != null) {
               addedUsers = new Long[orgEnrollmentStatus.length()];

               for (int i = 0; i < orgEnrollmentStatus.length(); i++) {
                  JSONObject user = orgEnrollmentStatus.getJSONObject(i);
                  Long loginId = addExternalEnrolledUsers(user);
                  addedUsers[i] = loginId;
               }
            }
         }

         JSONObject installationStatus = (JSONObject)mpmServerResponse.opt("INSTALLATION_STATUS");
         if (installationStatus != null) {
            JSONArray orgInstallationStatus = (JSONArray)installationStatus.opt("ORG_INSTALLATION_STATUS");
            if (orgInstallationStatus != null) {
               for (int i = 0; i < orgInstallationStatus.length(); i++) {
                  JSONObject user = orgInstallationStatus.getJSONObject(i);
                  addExternalInstallationStatus(user);
               }
            }
         }

         JSONObject orgProfileCount = (JSONObject)mpmServerResponse.opt("ORG_PROFILE_COUNT");
         if (orgProfileCount != null) {
            Long usedProfileCount = Long.parseLong(orgProfileCount.opt("USED_PROFILE_COUNT").toString());
            Long maxProfileCount = Long.parseLong(orgProfileCount.opt("MAX_PROFILE_COUNT").toString());
            updateProfileCount(usedProfileCount, maxProfileCount);
         }

         Boolean disenrollmentStatus = (Boolean)mpmServerResponse.opt("DISENROLLMENT_STATUS");
         if (disenrollmentStatus != null && disenrollmentStatus) {
            DeleteQuery deleteQuery = new DeleteQueryImpl("ADSMPMRestrictedDevices");
            CommonUtil.getPersistenceLite().delete(deleteQuery);
         }
      } catch (Exception var8) {
         var8.printStackTrace();
      }
   }

   public static String getRestrictedDevices() {
      String installationIds = null;

      try {
         StringBuilder sb = new StringBuilder();
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get("ADSMPMRestrictedDevices", (Criteria)null);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("ADSMPMRestrictedDevices");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               String instID = (String)row.get("INSTALLATION_ID");
               sb.append(instID);
               sb.append(",");
            }

            installationIds = sb.toString();
         }
      } catch (Exception var6) {
         out.log(Level.WARNING, var6.toString());
         out.log(Level.WARNING, Arrays.toString((Object[])var6.getStackTrace()));
      }

      return installationIds;
   }

   private static Long convertUTCToLocal(Long time) throws Exception {
      if (time <= 0L) {
         return 0L;
      } else {
         String dateFormat = "MMM dd,yyyy hh:mm:ss a";
         String localTime = TimeUtil.convertToTimeZone("UTC", new Date(time));
         SimpleDateFormat sdf = new SimpleDateFormat(dateFormat);
         return sdf.parse(localTime).getTime();
      }
   }

   public void startStatusThread(String installationIds) {
      try {
         DeviceHandler.ExternalMDMStatusThread thread = new DeviceHandler.ExternalMDMStatusThread(installationIds);
         Thread t = new Thread(thread);
         t.start();
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static MDMDataSource getMDMDSInstance() {
      if (mdmDataSource == null) {
         synchronized (DeviceEnrollHandler.class) {
            if (mdmDataSource == null) {
               Class<?> classObj = null;

               try {
                  String className = CommonUtil.getProductParamValue("MDM_DATA_SOURCE_IMPL");
                  classObj = Class.forName(className);
                  mdmDataSource = (MDMDataSource)classObj.newInstance();
               } catch (InstantiationException var4) {
                  out.log(Level.INFO, "Exception occured at getMDMDSInstance " + var4.getMessage());
               } catch (IllegalAccessException var5) {
                  out.log(Level.INFO, "Exception occured at getMDMDSInstance " + var5.getMessage());
               } catch (ClassNotFoundException var6) {
                  out.log(Level.INFO, "Exception occured at getMDMDSInstance " + var6.getMessage());
               }
            }
         }
      }

      return mdmDataSource;
   }

   public static boolean isAuthorizedDomains(JSONArray domains) {
      try {
         return getMDMDSInstance().isAuthorizedDomains(domains);
      } catch (Exception var2) {
         out.log(Level.SEVERE, ":: Exception in the isAuthorizedDomains::" + var2.getMessage(), (Throwable)var2);
         return false;
      }
   }

   public static JSONArray getUserDomainNameForDevice(String[] deviceIds) {
      JSONArray domainNames = new JSONArray();

      try {
         SelectQueryImpl selectQuery = new SelectQueryImpl(Table.getTable("ADSMPMEnrolledDevices"));
         selectQuery.addSelectColumn(Column.getColumn("ADSMPMEnrolledDevices", "DEVICE_ID"));
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "DOMAINNAME"));
         selectQuery.addSelectColumn(Column.getColumn("AaaLogin", "LOGIN_ID"));
         selectQuery.addJoin(new Join("ADSMPMEnrolledDevices", "AaaLogin", new String[]{"USER_ID"}, new String[]{"LOGIN_ID"}, 2));
         Criteria criteria = new Criteria(new Column("ADSMPMEnrolledDevices", "DEVICE_ID"), deviceIds, 8);
         selectQuery.setCriteria(criteria);
         DataObject dataObject = CommonUtil.getPersistence(new boolean[0]).get(selectQuery);
         Iterator rows = dataObject.getRows("AaaLogin");

         while (rows.hasNext()) {
            Row row = (Row)rows.next();
            domainNames.put((String)row.get("DOMAINNAME"));
         }
      } catch (Exception var7) {
         out.log(Level.SEVERE, ":: Exception in the getUserDomainNameForDevice::" + var7.getMessage(), (Throwable)var7);
      }

      return domainNames;
   }

   public class ExternalMDMStatusThread implements Runnable {
      private String selectedInstallationIds;

      public ExternalMDMStatusThread(String installationIds) {
         this.selectedInstallationIds = installationIds;
      }

      @Override
      public void run() {
         try {
            synchronized (this) {
               DeviceHandler.out.log(Level.INFO, "ExternalStatusUpdateThread - started");
               DeviceHandler.isStatusUpdateThreadRunning = true;
            }

            PushManager.updateExternalInstallationStatus(this.selectedInstallationIds);
         } catch (Exception var16) {
            var16.printStackTrace();
         } finally {
            synchronized (this) {
               DeviceHandler.isStatusUpdateThreadRunning = false;
               DeviceHandler.out.log(Level.INFO, "ExternalStatusUpdateThread - finished executing");
            }
         }
      }
   }
}
