package com.manageengine.idmf.fw.conditionalaccess.policies;

import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import java.util.Hashtable;
import java.util.TimeZone;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.json.JSONArray;
import org.json.JSONObject;

public interface CAPDataProviderInterface {
   Hashtable getAssociatedUserDetails(HttpServletRequest var1);

   TimeZone getTimeZone(HttpServletRequest var1);

   JSONArray getExtendedReportColumns();

   void constructExtendedColumnsQuery(SelectQuery var1);

   JSONObject getExtendedColumnsData(int var1, DataObject var2, JSONObject var3);

   DataObject getExtendedColumnsDataObject(int var1);

   boolean hasUpdatePermission(int var1);

   boolean isReorderAllowed();

   void setExtendedColumnsData(Object var1, boolean var2);

   JSONObject getFeatureLicenseDetails();

   boolean isPermissionCheckNeeded(HttpServletRequest var1, Integer var2, String var3);

   boolean isFeatureLicensed(Integer var1);

   void handleErrorResponse(HttpServletRequest var1, HttpServletResponse var2, Integer var3, String var4);

   ConditionalAccessRequestWrapper getRequestWrapper(HttpServletRequest var1);

   boolean isAuthorizedForAccessDevice(JSONObject var1);
}
