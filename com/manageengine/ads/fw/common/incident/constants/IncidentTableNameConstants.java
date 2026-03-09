package com.manageengine.ads.fw.common.incident.constants;

import com.manageengine.ads.fw.common.export.itext.ExportDataList;
import com.manageengine.ads.fw.common.incident.adapter.IncidentTabDataAdapter;
import com.manageengine.ads.fw.common.incident.export.IncidentTabExportData;
import java.util.Arrays;
import java.util.HashSet;

public class IncidentTableNameConstants {
   public final class ADSINCIDENTACTIVITYDETAILS {
      public static final String TABLE = "ADSIncidentActivityDetails";
      public static final String ACTIVITY_ID = "ACTIVITY_ID";
      public static final String ACTIVITY_NAME = "ACTIVITY_NAME";
      public static final String MESSAGE_KEY = "MESSAGE_KEY";
      public static final String HEADER_KEY = "HEADER_KEY";
   }

   public final class ADSINCIDENTPARTICIPANTSDATAHANDLER {
      public static final String TABLE = "ADSIncidentParticipantsDataHandler";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String TAB_ID = "TAB_ID";
      public static final String FIELD_ID = "FIELD_ID";
      public static final String PARTICIPANT_DISPLAY_NAME = "PARTICIPANT_DISPLAY_NAME";
      public static final String DATA_FORMATTER_CLASS = "DATA_FORMATTER_CLASS";
   }

   public final class ADSINCIDENTRULECRITERIAFIELDCOMPARISONOPTIONS {
      public static final String TABLE = "ADSIncidentRuleCriteriaFieldComparisonOptions";
      public static final String OPTION_ID = "OPTION_ID";
      public static final String OPTION_CLIENT_ID = "OPTION_CLIENT_ID";
      public static final String OPTION = "OPTION";
   }

   public final class ADSINCIDENTRULECRITERIAFIELDDETAILS {
      public static final String TABLE = "ADSIncidentRuleCriteriaFieldDetails";
      public static final String CRITERIA_FIELD_ID = "CRITERIA_FIELD_ID";
      public static final String CRITERIA_FIELD_NAME = "CRITERIA_FIELD_NAME";
      public static final String CRITERIA_FIELD_DISPLAY_NAME = "CRITERIA_FIELD_DISPLAY_NAME";
      public static final String CRITERIA_FIELD_TYPE_ID = "CRITERIA_FIELD_TYPE_ID";
      public static final String CRITERIA_FIELD_HANDLER_CLASS = "CRITERIA_FIELD_HANDLER_CLASS";
   }

   public final class ADSINCIDENTRULECRITERIAFIELDTYPES {
      public static final String TABLE = "ADSIncidentRuleCriteriaFieldTypes";
      public static final String CRITERIA_FIELD_TYPE_ID = "CRITERIA_FIELD_TYPE_ID";
      public static final String CRITERIA_FIELD_TYPE = "CRITERIA_FIELD_TYPE";
      public static final String FIELD_TYPE_CLIENT_ID = "FIELD_TYPE_CLIENT_ID";
   }

   public final class ADSINCIDENTRULECRITERIAFIELDVSOPTIONS {
      public static final String TABLE = "ADSIncidentRuleCriteriaFieldVsOptions";
      public static final String MAPPING_ID = "MAPPING_ID";
      public static final String CRITERIA_FIELD_ID = "CRITERIA_FIELD_ID";
      public static final String OPTION_ID = "OPTION_ID";
   }

   public final class ADSINCIDENTRULES {
      public static final String TABLE = "ADSIncidentRules";
      public static final String INCIDENT_RULE_ID = "INCIDENT_RULE_ID";
      public static final String INCIDENT_RULE_NAME = "INCIDENT_RULE_NAME";
      public static final String INCIDENT_RULE_DESCRIPTION = "INCIDENT_RULE_DESCRIPTION";
      public static final String CREATED_BY_USER_ID = "CREATED_BY_USER_ID";
      public static final String CREATED_BY = "CREATED_BY";
      public static final String INCIDENT_SEVERITY_ID = "INCIDENT_SEVERITY_ID";
      public static final String THRESHOLD_VALUE = "THRESHOLD_VALUE";
      public static final String THRESHOLD_TIME_RANGE = "THRESHOLD_TIME_RANGE";
      public static final String IS_ENABLED = "IS_ENABLED";
   }

   public final class ADSINCIDENTRULEVSUSER {
      public static final String TABLE = "ADSIncidentRuleVsUser";
      public static final String RULE_VS_USER_MAPPING_ID = "RULE_VS_USER_MAPPING_ID";
      public static final String INCIDENT_RULE_ID = "INCIDENT_RULE_ID";
      public static final String ASSIGN_TO = "ASSIGN_TO";
      public static final String USER_NAME = "USER_NAME";
   }

   public final class ADSINCIDENTS {
      public static final String TABLE = "ADSIncidents";
      public static final String INCIDENT_ID = "INCIDENT_ID";
      public static final String INCIDENT_NAME = "INCIDENT_NAME";
      public static final String INCIDENT_DESCRIPTION = "INCIDENT_DESCRIPTION";
      public static final String CREATED_BY_USER_ID = "CREATED_BY_USER_ID";
      public static final String CREATED_BY = "CREATED_BY";
      public static final String CREATED_TIME = "CREATED_TIME";
      public static final String CLOSED_TIME = "CLOSED_TIME";
      public static final String DUE_DATE = "DUE_DATE";
      public static final String SEVERITY_ID = "SEVERITY_ID";
      public static final String STATUS_ID = "STATUS_ID";
      public static final String IS_NOTES_AVAILABLE = "IS_NOTES_AVAILABLE";
   }

   public final class ADSINCIDENTSEVERITY {
      public static final String TABLE = "ADSIncidentSeverity";
      public static final String SEVERITY_ID = "SEVERITY_ID";
      public static final String SEVERITY_COLOUR = "SEVERITY_COLOUR";
      public static final String SEVERITY = "SEVERITY";
      public static final String IS_CUSTOMIZED = "IS_CUSTOMIZED";
      public static final String CREATED_BY = "CREATED_BY";
   }

   public final class ADSINCIDENTSTATUS {
      public static final String TABLE = "ADSIncidentStatus";
      public static final String STATUS_ID = "STATUS_ID";
      public static final String STATUS_COLOUR = "STATUS_COLOUR";
      public static final String STATUS = "STATUS";
      public static final String STATUS_UPDATE_ACTION = "STATUS_UPDATE_ACTION";
      public static final String IS_CUSTOMIZED = "IS_CUSTOMIZED";
      public static final String IS_DEFAULT = "IS_DEFAULT";
   }

   public final class ADSINCIDENTUITABDETAILS {
      public static final String TABLE = "ADSIncidentUITabDetails";
      public static final String TAB_ID = "TAB_ID";
      public static final String TAB_NAME = "TAB_NAME";
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
      public static final String UI_COMPONENT_TYPE = "UI_COMPONENT_TYPE";
      public static final String TAB_DATA_HANDLER_CLASS = "TAB_DATA_HANDLER_CLASS";
      public static final String PRIORITY = "PRIORITY";
   }

   public final class ADSINCIDENTUSERDATA {
      public static final String TABLE = "ADSIncidentUserData";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String OVERALL_CLOSING_TIME = "OVERALL_CLOSING_TIME";
      public static final String AVERAGE_CLOSING_TIME = "AVERAGE_CLOSING_TIME";
      public static final String TOTAL_NUMBER_OF_INCIDENTS = "TOTAL_NUMBER_OF_INCIDENTS";
      public static final String TOTAL_NUMBER_OF_INCIDENTS_CLOSED = "TOTAL_NUMBER_OF_INCIDENTS_CLOSED";
   }

   public final class ADSINCIDENTVSUSER {
      public static final String TABLE = "ADSIncidentVsUser";
      public static final String INCIDENT_VS_USER_MAPPING_ID = "INCIDENT_VS_USER_MAPPING_ID";
      public static final String INCIDENT_ID = "INCIDENT_ID";
      public static final String ASSIGN_TO = "ASSIGN_TO";
      public static final String USER_NAME = "USER_NAME";
   }

   public static class ADSIncidentTabSecurityConstants {
      public static final String ALLOWED_TAB_HANDLER_CLASS = IncidentTabExportData.class.getName();
      public static final HashSet<String> ALLOWED_TAB_HANDLER_INTERFACE = new HashSet<>(
         Arrays.asList(IncidentTabDataAdapter.class.getName(), ExportDataList.class.getName())
      );
   }
}
