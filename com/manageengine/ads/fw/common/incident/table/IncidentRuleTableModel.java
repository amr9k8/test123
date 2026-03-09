package com.manageengine.ads.fw.common.incident.table;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.SortColumn;
import com.manageengine.ads.fw.common.client.request.handler.ClientRequestHandler;
import com.manageengine.ads.fw.common.i18n.ADSResourceBundle;
import com.manageengine.ads.fw.common.i18n.I18N;
import com.manageengine.ads.fw.common.incident.adapter.IncidentAdapterFactory;
import com.manageengine.ads.fw.common.incident.util.IncidentDBUtil;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.table.model.ClientTableDBModel;
import com.manageengine.ads.fw.common.table.request.handler.BaseClientTableRequestHandler;
import com.manageengine.ads.fw.common.table.request.handler.ClientTableDBRequestHandler;
import com.manageengine.ads.fw.common.util.StringUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

public class IncidentRuleTableModel extends ClientTableDBModel {
   private static final Logger LOGGER = Logger.getLogger(IncidentRuleTableModel.class.getName());

   @Override
   public SelectQuery getDefaultSelectQuery() {
      SelectQuery selectQuery = IncidentDBUtil.getIncidentRuleSelectQuery(null, null);
      selectQuery.removeSelectColumn(Column.getColumn(null, "*"));
      return selectQuery;
   }

   @Override
   protected SortColumn getDefaultSortColumn(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      return new SortColumn(Column.getColumn("ADSIncidentRules", "INCIDENT_RULE_NAME"), true);
   }

   @Override
   protected Criteria getDefaultCriteria(ClientRequestHandler requestHandler, ClientTableDBRequestHandler tableRequestHandler) throws BaseStatusCode {
      return IncidentAdapterFactory.getIncidentRuleAdapter().getIncidentRuleTableAccessCriteria(requestHandler.getUserID());
   }

   @Override
   public JSONArray customizeSearchResults(ClientRequestHandler requestHandler, BaseClientTableRequestHandler tableRequestHandler, JSONArray resultJsonArray) throws BaseStatusCode {
      ADSResourceBundle adsResourceBundle = null;

      try {
         adsResourceBundle = I18N.getInstance().getBundle(requestHandler.getLocale());
      } catch (Exception var12) {
         throw BaseStatusCode.getBaseStatusCode(1003);
      }

      String isCustomSeverity = "ADSIncidentSeverity_IS_CUSTOMIZED";
      String severityColumn = "ADSIncidentSeverity_SEVERITY";
      String isEnabled = "ADSIncidentRules_IS_ENABLED";

      for (int i = 0; i < resultJsonArray.length(); i++) {
         JSONObject resultObj = null;

         try {
            resultObj = resultJsonArray.getJSONObject(i);
            String severity = resultObj.optString(severityColumn, null);
            if (!StringUtil.isNullOrEmpty(severity)) {
               if (resultObj.optBoolean(isCustomSeverity, false)) {
                  resultObj.put(severityColumn, severity);
               } else {
                  resultObj.put(severityColumn, adsResourceBundle.getString(severity));
               }
            }

            resultObj.put("disabledRow", !resultObj.optBoolean(isEnabled));
         } catch (JSONException var11) {
            LOGGER.log(Level.SEVERE, "Exception while translating row in result array ", (Throwable)var11);
         }
      }

      return resultJsonArray;
   }
}
