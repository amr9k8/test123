package com.manageengine.ads.fw.common.incident.data.validator;

import com.adventnet.ds.query.Column;
import com.adventnet.ds.query.Criteria;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.response.BaseStatusCode;
import com.manageengine.ads.fw.common.util.StringUtil;

public class IncidentDataValidator {
   private static final int INCIDENT_NAME_MAX_LENGTH = 250;
   private static final int INCIDENT_DESCRIPTION_MAX_LENGTH = 1000;

   public static boolean isValidIncidentName(String incidentName, Long incidentId) throws BaseStatusCode {
      boolean isValidName = false;
      if (!StringUtil.isNullOrEmpty(incidentName) && incidentName.length() <= 250) {
         Criteria criteria = new Criteria(Column.getColumn("ADSIncidents", "INCIDENT_NAME"), incidentName, 0);
         if (incidentId != null) {
            criteria = criteria.and(Column.getColumn("ADSIncidents", "INCIDENT_ID"), incidentId, 1);
         }

         if (DBUtilHandler.getTotalCount("ADSIncidents", criteria) > 0L) {
            throw BaseStatusCode.getBaseStatusCode(2000, "ads.incident.duplicate_name");
         }

         isValidName = true;
      }

      return isValidName;
   }

   public static boolean isValidIncidentDescription(String incidentDescription) {
      return incidentDescription != null && incidentDescription.length() <= 1000;
   }

   public static boolean isValidDueDate(Long dueDate, Row incidentRow) {
      Long incidentCreationTime = (Long)incidentRow.get("CREATED_TIME");
      return dueDate > incidentCreationTime;
   }
}
