package com.manageengine.ads.fw.common.reports.adapter;

import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.reports.util.ReportsUtil;
import org.json.JSONArray;
import org.json.JSONObject;

public interface CustomReportsAdapter {
   void setDefaultView(DataObject var1, Object var2, long var3) throws Exception;

   void prepareCustomReportsDOPostProcess(JSONObject var1, DataObject var2, Object var3) throws Exception;

   void prepareDOForCustomWidgetReport(JSONObject var1, DataObject var2, Long var3) throws Exception;

   void addCustomReportPostProcess(Long var1, long var2) throws Exception;

   void getCriteriaFields(JSONObject var1) throws Exception;

   default JSONObject hasCloneAccess(Long userID, Long reportId, DataObject reportsVsUserDO) throws Exception {
      return ReportsUtil.createAccessConfig(true);
   }

   default JSONObject hasEditAccess(Long userID, Long reportId, DataObject reportsVsUserDO) throws Exception {
      return ReportsUtil.createAccessConfig(true);
   }

   default JSONObject hasDeleteAccess(Long userID, Long reportId, DataObject reportsVsUserDO) throws Exception {
      return ReportsUtil.createAccessConfig(true);
   }

   default JSONObject hasShareAccess(Long userID, Long reportId, DataObject reportsVsUserDO) throws Exception {
      return ReportsUtil.createAccessConfig(true);
   }

   int addCustomReportPreProcess(JSONObject var1) throws Exception;

   void deleteCustomReportsPreProcess(JSONObject var1, DataObject var2) throws Exception;

   void deleteCustomReportsPostProcess(JSONObject var1) throws Exception;

   JSONObject modifyEditCustomWidgetReportResponse(JSONObject var1, DataObject var2, JSONObject var3) throws Exception;

   JSONArray manageCustomReportsPostProcess(JSONArray var1, DataObject var2) throws Exception;

   default Criteria modifyManageCustomReportsCriteria(Criteria criteria, Long[] reportIds, String searchParams, Boolean isOwner) throws Exception {
      return criteria;
   }

   default SelectQuery modifyManageCustomReportSQ(SelectQuery selectQuery) throws Exception {
      return selectQuery;
   }

   default SelectQuery modifyCustomReportsCreatorsSQ(SelectQuery selectQuery) throws Exception {
      return selectQuery;
   }

   default JSONArray getCustomReportsCreatorsPostProcess(DataObject reportsDobj, JSONArray response) throws Exception {
      return response;
   }
}
