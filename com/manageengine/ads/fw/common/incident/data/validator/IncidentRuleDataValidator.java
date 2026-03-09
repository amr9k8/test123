package com.manageengine.ads.fw.common.incident.data.validator;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.DataAccessException;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.StringUtil;

public class IncidentRuleDataValidator {
   private static final int INCIDENT_RULE_NAME_MAX_LENGTH = 180;
   private static final int INCIDENT_RULE_DESCRIPTION_MAX_LENGTH = 1000;

   public static boolean isValidIncidentRuleName(String incidentRuleName, Long incidentRuleId) throws DataAccessException, BaseStatusCode {
      boolean isValidRuleName = false;
      if (!StringUtil.isNullOrEmpty(incidentRuleName) && incidentRuleName.length() <= 180) {
         Criteria criteria = new Criteria(Column.getColumn("ADSIncidentRules", "INCIDENT_RULE_NAME"), incidentRuleName, 0);
         if (incidentRuleId != null) {
            criteria = criteria.and(Column.getColumn("ADSIncidentRules", "INCIDENT_RULE_ID"), incidentRuleId, 1);
         }

         if (DBUtilHandler.getTotalCount("ADSIncidentRules", criteria) > 0L) {
            throw BaseStatusCode.getBaseStatusCode(2000, "ads.incident.duplicate_rule_name");
         }

         isValidRuleName = true;
      }

      return isValidRuleName;
   }

   public static boolean isValidIncidentRuleDescription(String incidentRuleDescription) {
      return incidentRuleDescription == null || incidentRuleDescription.length() <= 1000;
   }
}
