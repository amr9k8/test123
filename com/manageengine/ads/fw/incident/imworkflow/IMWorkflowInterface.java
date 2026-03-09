package com.manageengine.ads.fw.incident.imworkflow;

import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Properties;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public interface IMWorkflowInterface {
   String getColumnValue(Long var1, String var2);

   void updateIMWFInputs(IMDataTemplate var1, IMDataTemplate var2, Long var3, JSONArray var4, ArrayList<Long> var5, boolean var6) throws Exception;

   Properties getWFCredentials(Properties var1) throws Exception;

   String checkTemplateStatus(Long var1) throws Exception;

   String exportAction(JSONObject var1);

   boolean isAdminUser(Long var1);

   void addDelegationDetails(JSONObject var1, Long var2) throws Exception;

   void downloadFile(HttpServletRequest var1, HttpServletResponse var2);

   String getEmailBody(String var1, JSONObject var2);

   String formatDate(Long var1, HttpSession var2);

   String decryptRequestString(String var1);

   boolean isAuthorised(String var1, HttpServletRequest var2);

   boolean isAuthorised(String var1, Long var2);

   void auditTemplateChange(DataObject var1, String var2);

   void auditCredentialChange(int var1, String var2);

   JSONArray getInputOptions(String var1) throws Exception;

   boolean isDailyLimitExceeded(String var1);

   void updateDailyCount(String var1);

   String getSeverityString(String var1, String var2, String var3);

   boolean checkCredentials(String var1);

   HashMap getInputDetails(JSONObject var1, String var2, Long var3, String var4, Boolean var5, Long var6);

   void updateExecutionStatus(String var1, Long var2, String var3, String var4);

   Boolean updateWorkflowDetailsInProfile(JSONObject var1, Long var2) throws Exception;

   JSONObject getConfiguredWorkFlow(Long var1, Long var2) throws Exception;

   JSONObject getProductCustomQueries(String var1);

   void setProductCustomData(JSONObject var1, DataObject var2, Long var3);

   boolean isAllowedToViewTemplate(Long var1, Long var2);

   JSONObject getIntegrationDetails(Long var1);

   void updateIntegrationDetails(Long var1, boolean var2);

   Object implementProductCustomExecutionLogic(String var1, Object var2);

   Criteria getCustomProductCriteria(JSONObject var1) throws DataAccessException;
}
