package com.manageengine.ads.fw.mobile.mobilemanager.enrollment;

import com.adventnet.ds.query.SelectQuery;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONArray;

public interface MailDataSource {
   JSONArray getDomainList(Long var1);

   ArrayList getTaskSchedulers(String var1, HttpServletRequest var2);

   ArrayList getTaskSchedulers(String var1, Long var2, HttpServletRequest var3);

   String getDefaultDomainName(Long var1);

   void viewScheduler(HttpServletRequest var1, DynaValidatorForm var2);

   void getAgentSchedulerDetails(HttpServletRequest var1, DynaValidatorForm var2);

   ArrayList getSelectedObjectsGuids(Long var1, Properties var2);

   void setSelectedObjectsGuids(DynaValidatorForm var1, Properties var2);

   void saveSchedulers(Hashtable var1, DynaValidatorForm var2, HttpServletRequest var3, Properties var4);

   void saveSchedulers(Hashtable var1, Long var2, Properties var3, Hashtable var4, Hashtable var5, HttpServletRequest var6);

   void sendMailTask(Long var1);

   void installAppsTask(Long var1);

   String getScheduleId(String var1);

   String changeAdminStatus(String var1, Long var2);

   String getOuDN(String var1, String var2);

   SelectQuery getSQForUsers(Hashtable var1);

   ArrayList getParentOUs(ArrayList var1);

   String getTimeinCustomFormat(Long var1, HttpServletRequest var2);

   boolean uploadFile(String var1, HttpServletRequest var2, String var3);

   void updateInstallationStatus(Long var1);

   void syncAppStatusExternalMDM(Long var1);

   Properties getExternalStatusSchedulerDetails(String var1);

   ArrayList<Properties> getUsersList(Hashtable var1);

   boolean sendApnsCertExpiredMail();

   void disableMDMSchedulers();

   void disableExternalStatusSyncSchedulers();
}
