package com.manageengine.ads.fw.common.reports.adapter;

import com.adventnet.ds.query.QueryConstructionException;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.reports.ReportsConstants;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.json.JSONObject;

public interface ReportsAdapter {
   void addReportsAuditEntry(ReportsConstants.AuditConstants var1, String var2);

   void addScheduleAuditEntry(ReportsConstants.AuditConstants var1, ArrayList<String> var2);

   void addMetrackerReportEntry(long var1);

   void addMetrackerReportScheduleEntry(JSONObject var1);

   JSONObject modifyReportsRequest(JSONObject var1, ClientRequestHandler var2) throws Exception;

   boolean hasCategories(Long var1, Long var2) throws DataAccessException, QueryConstructionException, SQLException;

   List<Long> getVisibleModules(Long var1) throws DataAccessException;

   List<String> getSummaryExcludeFields() throws DataAccessException;

   List<String> getCriteriaExcludeFields() throws DataAccessException;

   void preReportsManagement(JSONObject var1, Long var2) throws Exception;

   void postReportsManagement(JSONObject var1, Long var2) throws Exception;

   default Set<Long> filterDeletableReportGroupIds(Set<Long> groupIds, DataObject reportsDO) throws Exception {
      return groupIds;
   }
}
