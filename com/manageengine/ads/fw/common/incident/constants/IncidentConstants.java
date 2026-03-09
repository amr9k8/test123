package com.manageengine.ads.fw.common.incident.constants;

import com.manageengine.ads.fw.common.api.AuthenticationConstants;
import com.manageengine.ads.fw.common.incident.IncidentManagementConstants;
import com.manageengine.ads.fw.common.incident.IncidentManagementInterface;
import java.util.Arrays;
import java.util.HashSet;

public class IncidentConstants {
   public final class AdditionalData {
      public static final String ADDITIONAL_DATA = "ADDITIONAL_DATA";
      public static final String KEY = "KEY";
      public static final String VALUE = "VALUE";
   }

   public final class FieldConstants {
      public static final String ID = "INCIDENT_ID";
      public static final String INCIDENT_TIME = "INCIDENT_TIME";
      public static final String MESSAGE = "MESSAGE";
      public static final String FORMATTED_MESSAGE = "FORMATTED_MESSAGE";
      public static final String TITLE = "TITLE";
      public static final String TEXT = "TEXT";
      public static final String ADDED_BY = "INCIDENT_ADDED_BY";
      public static final String DESCRIPTION = "DESCRIPTION";
      public static final String TAB = "ADSF_INCIDENT_TAB";
      public static final String UUID = "INCIDENT_UUID";
      public static final String LOG_OBTAINED_FROM = "LOG_OBTAINED_FROM";
   }

   public final class ImplClasses {
      public static final String UTIL_ADAPTER_IMPL = "INCIDENT_UTIL_IMPL";
      public static final String DETAILS_ADAPTER_IMPL = "INCIDENT_DETAILS_IMPL";
      public static final String TAB_DATA_PROVIDER_ADAPTER_IMPL = "INCIDENT_TAB_DATA_ADAPTER_IMPL";
      public static final String RULE_ADAPTER_IMPL = "INCIDENT_RULE_ADAPTER_IMPL";
   }

   public static class IncidentSecurityConstants {
      public static final HashSet<String> ALLOWED_IMPL_CLASS = new HashSet<>(
         Arrays.asList(IncidentManagementInterface.class.getName(), IncidentManagementConstants.class.getName(), AuthenticationConstants.class.getName())
      );
   }

   public final class ParticipantConstants {
      public static final String ACTORS = "ACTORS";
      public static final String NAME = "NAME";
      public static final String TITLE = "TITLE";
      public static final String VALUE = "VALUE";
   }

   public final class RemediationConstants {
      public static final String NO_ACTION_TAKEN_TEXT = "ads.common.text.no_action_taken";
      public static final boolean NO_ACTION_TAKEN_ICON = false;
      public static final String SUCCESS_TEXT = "ads.common.text.success";
      public static final String SUCCESS_ICON = "fw-inline-icon fw-icn-thumb fw-mt-m6";
      public static final String FAILED_TEXT = "ads.common.text.failed";
      public static final boolean FAILED_ICON = false;
      public static final String REMEDIATION_DATA = "REMEDIATION_DATA";
      public static final String EXPORT_KEY = "ads.incident.remediation_taken";
      public static final String TEXT = "TEXT";
      public static final String ICON = "ICON";
   }

   public final class RequestConstants {
      public static final String INCIDENT_AGE = "INCIDENT_AGE";
      public static final String IS_CLOSED = "IS_CLOSED";
      public static final String CREATED_TIME_MILLIS = "CREATED_TIME_MILLIS";
      public static final String DUE_DATE_CLASS_COLUMN = "DUE_DATE_CLASS";
      public static final String OVERDUE_CLASS = "text-red";
      public static final String TABS = "TABS";
      public static final String TAB_COMPONENTS = "TAB_COMPONENTS";
      public static final String KEY = "KEY";
      public static final String VALUE = "VALUE";
      public static final String ASSIGNEE = "ASSIGNEE";
      public static final String SEVERITY = "SEVERITY";
      public static final String STATUS = "STATUS";
      public static final String COLOR = "COLOR";
      public static final String ID = "id";
      public static final String TITLE = "title";
      public static final String SERVER_VALUE = "SERVER_VALUE";
      public static final String CLIENT_VALUE = "CLIENT_VALUE";
      public static final String INCIDENT_DATA = "INCIDENT_DATA";
      public static final String INCIDENT_TAB_DATA = "INCIDENT_TAB_DATA";
      public static final String INCIDENT_LIST = "INCIDENT_LIST";
      public static final String SHOW_MORE_DETAILS = "SHOW_MORE_DETAILS";
      public static final String START_FROM = "START_FROM";
      public static final String LIMIT = "LIMIT";
      public static final String SEARCH_VALUE = "SEARCH_VALUE";
      public static final String DISABLED_ROW = "disabledRow";
      public static final String INCIDENT_RULE_DATA = "INCIDENT_RULE_DATA";
      public static final String TIMEZONE = "TIMEZONE";
      public static final String GET_REMEDIATION_DATA = "GET_REMEDIATION_DATA";
   }

   public final class RuleConstants {
      public final class RuleCriteriaConstants {
         public static final String RULE_SELECT_OPERATORS = "OPERATORS";
         public static final String OPTIONS = "options";
         public static final String OPTION_VALUE = "value";
         public static final String OPTION_TITLE = "title";
         public static final String CRITERIA_FIELDS = "FIELDS";
         public static final String CRITERIA_GROUPS = "groups";
         public static final String OPTION_ID = "id";
         public static final String DEFAULT_VALUE = "defaultValue";
         public static final String DEFAULT_TITLE = "defaultTitle";
         public static final String VALUE_OPTIONS = "valueOptions";
         public static final String FIELD_TYPE = "type";
         public static final String RULE_CRITERIA = "RULE_CRITERIA";
         public static final String IS_ARR = "isArr";
         public static final String LOGIC = "logic";
         public static final String CRITERIA = "crit";
         public static final String KEY = "key";
         public static final String TITLE = "title";
         public static final String CONDITION = "condi";
         public static final int NUMBER_FIELD_TYPE = 101;
         public static final int TEXT_FIELD_TYPE = 102;
         public static final int SELECT_FIELD_TYPE = 103;
      }

      public final class Strings {
         public static final String INCIDENT_CREATION_SEPARATOR = "_";
      }
   }

   public final class Strings {
      public static final String UI_TABLE_COLUMN_NAME_SPLITTER = "_";
      public static final String UI_TABLE_COLUMN_FILTER_SPLITTER = ":";
   }

   public final class TabNameConstants {
      public static final String EVIDENCE = "EVIDENCE";
      public static final String NOTES = "NOTES";
      public static final String ACTIVITY = "ACTIVITY";
   }
}
