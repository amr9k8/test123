package com.manageengine.ads.fw.mobile.mobilemanager.mdm;

import com.adventnet.ds.query.SelectQuery;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import org.json.JSONArray;
import org.json.JSONObject;

public interface MDMDataSource {
   JSONArray getDomainList(Long var1);

   String getTimeinCustomFormat(Long var1, HttpServletRequest var2);

   String getDefaultDomainName();

   SelectQuery getSQForUsers(Hashtable var1);

   ArrayList<Properties> getUsersList(Hashtable var1);

   JSONObject getAccessUrlProps();

   JSONObject getSchedulerDetails(HttpServletRequest var1);

   JSONObject saveSchedulerDetails(HttpServletRequest var1);

   JSONObject enableDisableScheduler(HttpServletRequest var1);

   void disableMDMSchedulers();

   boolean isAuthorizedDomains(JSONArray var1);

   HashMap<String, String> getCustomConfigurationEntries();
}
