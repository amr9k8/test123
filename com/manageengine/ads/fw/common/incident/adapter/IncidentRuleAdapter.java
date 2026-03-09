package com.manageengine.ads.fw.common.incident.adapter;

import com.adventnet.ds.query.Criteria;
import com.adventnet.ds.query.SelectQuery;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.incident.rule.IncidentRule;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import java.util.ArrayList;

public interface IncidentRuleAdapter {
   Criteria getIncidentRuleTableAccessCriteria(Long var1);

   void modifyRuleSelectQuery(SelectQuery var1);

   void clearExistingRuleCriteria(Long var1, DataObject var2) throws BaseStatusCode;

   boolean enableOrDisableRules(Long var1, Long[] var2, ArrayList<String> var3, Boolean var4) throws BaseStatusCode;

   IncidentRule getIncidentRuleInstance(Row var1, DataObject var2);

   void deleteIncidentRules(Long var1, Long[] var2, ArrayList<String> var3);

   void postIncidentRuleSave(Long var1, Long var2, String var3, boolean var4);

   void preIncidentRuleSave(Long var1, Long var2, String var3, boolean var4) throws BaseStatusCode;
}
