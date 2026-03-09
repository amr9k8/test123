package com.manageengine.ads.fw.common.compliance.reporter.constants;

public final class ComplianceConstants {
   public static final String COMPLIANCE_TABLE_DATA = "ComplianceTableData";
   public static final String COMPLIANCE_DB_POPULATION_XML_PATH = "conf/adsf/common/compliance/ComplianceDBEntries.xml";

   public static class ComplianceColumnNameConstants {
      public static final String POLICY_ID = "POLICY_ID";
      public static final String POLICY_NAME = "POLICY_NAME";
      public static final String DESCRIPTION = "DESCRIPTION";
      public static final String IS_PREDEFINED = "IS_PREDEFINED";
      public static final String IS_SECURITY_POSTURE = "IS_SECURITY_POSTURE";
      public static final String IS_ANALYSIS_SUPPORTED = "IS_ANALYSIS_SUPPORTED";
      public static final String IS_PROMOTION_REQUIRED = "IS_PROMOTION_REQUIRED";
      public static final String IS_ENABLED = "IS_ENABLED";
      public static final String ACT_ID = "ACT_ID";
      public static final String ACT_NAME = "ACT_NAME";
      public static final String GROUP_ID = "GROUP_ID";
      public static final String GROUP_CATEGORY_ID = "GROUP_CATEGORY_ID";
      public static final String GROUP_CATEGORY_NAME = "GROUP_CATEGORY_NAME";
      public static final String ORDER = "ORDER";
      public static final String PRODUCT_ID = "PRODUCT_ID";
      public static final String GROUP_NAME = "GROUP_NAME";
      public static final String GRAPH_TYPE = "GRAPH_TYPE";
      public static final String SUB_HEAD = "SUB_HEAD_NAME";
      public static final String CRITERIA_NAME = "CRITERIA_NAME";
      public static final String CRITERIA_COMPONENT = "CRITERIA_COMPONENT";
      public static final String REPORT_ID = "REPORT_ID";
      public static final String REPORT_NAME = "REPORT_NAME";
      public static final String PRODUCT_REPORT_NAME = "PRODUCT_REPORT_NAME";
      public static final String REPORT_CRITERIA = "REPORT_CRITERIA";
      public static final String SCHEDULED_EXPORT_CRITERIA_TYPE = "SCHEDULED_EXPORT_CRITERIA_TYPE";
      public static final String GRAPH_COLOUR = "GRAPH_COLOUR";
      public static final String REPORT_TYPE = "REPORT_TYPE";
      public static final String REPORT_GRAPH_TYPE = "REPORT_GRAPH_TYPE";
      public static final String GRAPH_X_COLUMN = "X_COLUMN";
      public static final String GRAPH_Y_COLUMN = "Y_COLUMN";
      public static final String IS_REPORT_GRAPH_AVAILABLE = "IS_REPORT_GRAPH_AVAILABLE";
      public static final String FIELD_ID = "FIELD_ID";
      public static final String FIELD_NAME = "FIELD_NAME";
      public static final String DISPLAY_NAME = "DISPLAY_NAME";
      public static final String IS_SELECTED = "IS_SELECTED";
      public static final String IS_VIEW_FIELD = "IS_VIEW_FIELD";
      public static final String CRITERIA_COMPONENT_ID = "CRITERIA_COMPONENT_ID";
      public static final String CRITERIA_MULTI_GROUP_NAME = "CRITERIA_MULTI_GROUP_NAME";
      public static final String CRITERIA_UI_COMPONENT_TYPE = "CRITERIA_UI_COMPONENT_TYPE";
      public static final String CRITERIA_COMPONENT_NAME = "CRITERIA_COMPONENT_NAME";
      public static final String CRITERIA_FIELD_ID = "CRITERIA_FIELD_ID";
      public static final String ID_COLUMN = "ID_COLUMN";
      public static final String IS_SEARCHABLE = "IS_SEARCHABLE";
      public static final String ADDITIONAL_REQUEST_PARAMETERS = "ADDITIONAL_REQUEST_PARAMETERS";
      public static final String ADDITIONAL_CRITERIA_DATA_SOURCE = "CRITERIA_DATA_SOURCE";
      public static final String SOURCE_SELECTION = "SOURCE_SELECTION";
      public static final String SELECTOR_DISPLAY = "SELECTOR_DISPLAY_NAME";
      public static final String PARENT_COMPONENT_NAME = "PARENT_COMPONENT_NAME";
      public static final String ADSFIELD_ID = "ADSFIELD_ID";
      public static final String MAP_ID = "MAP_ID";
      public static final String COMPONENT_ID = "COMPONENT_ID";
      public static final String EXPORT_MODE = "EXPORT_MODE";
      public static final String EXPORT_MODE_NAME = "DISPLAY_NAME";
      public static final String EXPORT_MODE_ORDER = "ORDER";
      public static final String TAB_NAME = "TAB_NAME";
      public static final String TAB_ID = "TAB_ID";
      public static final String IS_CHECKED = "IS_CHECKED";
      public static final String PRIORITY_ID = "PRIORITY_ID";
   }

   public static class ComplianceCriteriaComponentDataSource {
      public static final String DATABASE = "DATABASE";
      public static final String USER_INPUT = "USER_INPUT";
      public static final String TABLE_MODEL = "TABLE_MODEL";
      public static final String PRODUCT_REQUEST = "PRODUCT_REQUEST";
   }

   public static class ComplianceManagerConstants {
      public static final String ACTION = "ACTION";
      public static final String ENABLE_OR_DISABLE = "ENABLE_OR_DISABLE";
      public static final String LOAD_FOR_ADD_COMPLIANCE = "LOAD_ADD_COMPLIANCE";
      public static final String CREATE_COMPLIANCE = "CREATE_COMPLIANCE";
      public static final String EDIT_COMPLIANCE = "EDIT_COMPLIANCE";
      public static final String UPDATE_COMPLIANCE = "UPDATE_COMPLIANCE";
      public static final String DELETE_COMPLIANCE = "DELETE_COMPLIANCE";
      public static final String REQUIRED_DATA = "REQUIRED_DATA";
      public static final String COMP_DATA = "COMP_DATA";
      public static final String TAB_CRITERIA = "TAB_CRITERIA";
      public static final String REPORT_CRITERIA = "REPORT_CRITERIA";
      public static final String REPORT_GROUP_LIST = "REPORT_GROUP_LIST";
      public static final String RULE_DATA = "RULE_DATA";
      public static final String ADD_UPDATE_SCHEDULE = "addUpdateSchedule";
      public static final String DELETE_SCHEDULE = "deleteSchedule";
      public static final String ENABLE_OR_DISABLE_SCHEDULE = "enableOrDisableSchedule";
      public static final String PRODUCT_IDS_FOR_REPORT = "productIdsForReport";
      public static final String PRODUCT_IDS_FOR_ANALYSIS = "productIdsForAnalysis";
      public static final String DEVICE_NOT_AVAILABLE = "deviceNotAvailable";
      public static final String DISPLAY_TEXT = "displayText";
      public static final String REMOVE_NOT_AVAILABLE_MESSAGE = "removeNotAvailableMessage";
   }

   public static class ComplianceTableNameConstants {
      public static final String COMPLIANCE_POLICY = "CompliancePolicy";
      public static final String COMPLIANCE_POLICY_ACT = "CompliancePolicyAct";
      public static final String COMPLIANCE_POLICY_ACT_TO_GROUP = "CompliancePolicyActToGroup";
      public static final String COMPLIANCE_POLICY_TO_GROUP = "ComplianceReportGroupToPolicy";
      public static final String COMPLIANCE_REPORT_GROUP = "ComplianceReportGroup";
      public static final String COMPLIANCE_REPORT_GROUP_VS_TAB = "ComplianceReportGroupVsTab";
      public static final String COMPLIANCE_TABS = "ComplianceTabs";
      public static final String COMPLIANCE_REPORT_GROUP_CRITERIA = "ComplianceReportGroupCriteria";
      public static final String COMPLIANCE_REPORT_DETAILS = "ComplianceReportDetails";
      public static final String COMPLIANCE_REPORT_GRAPH_DETAILS = "ComplianceReportGraphDetails";
      public static final String COMPLIANCE_REPORT_VS_FIELDS = "ComplianceReportVsFields";
      public static final String COMPLIANCE_REPORT_FIELD_DETAILS = "ComplianceReportFieldDetails";
      public static final String COMPLIANCE_USER_SELECTED_REPORT_FIELD_DETAILS = "ComplianceReportUserSelectedFields";
      public static final String COMPLIANCE_CATEGORY_CRITERIA = "ComplianceCategoryCriteria";
      public static final String COMPLIANCE_REPORT_GROUP_VS_CRITERIA_COMPONENT = "ComplianceReportGroupVsCriteriaComponent";
      public static final String COMPLIANCE_ADDITIONAL_CRITERIA_COMPONENT = "ComplianceAdditionalCriteriaComponent";
      public static final String COMPLIANCE_ADDITIONAL_CRITERIA_FIELDS = "ComplianceAdditionalCriteriaFields";
      public static final String MANAGE_COMPLIANCE_TABLE = "MANAGE_COMPLIANCE";
      public static final String COMPLIANCE_SCHEDULE_TABLE = "COMPLIANCE_SCHEDULE";
      public static final String COMPLIANCE_EXPORT_MODES_TABLE = "ADSComplianceExportModes";
      public static final String COMPLIANCE_COUNTRY_MAPPING = "ADSComplianceVsCountry";
   }

   public static class ExportColumnNameConstants {
      public static final String EXPORT_ID = "EXPORT_ID";
      public static final String ADDITIONAL_PARAMS = "ADDITIONAL_PARAMS";
      public static final String EXPORT_FREQUENCY = "EXPORT_FREQUENCY";
      public static final String EXPORT_TIME_TYPE = "EXPORT_TIME_TYPE";
      public static final String EXPORT_FORMAT = "EXPORT_FORMAT";
      public static final String HISTORY_ID = "HISTORY_ID";
      public static final String DOWNLOAD_PATH = "DOWNLOAD_PATH";
   }

   public static class ExportConstants {
      public static final String EXPORT_ID = "EXPORT_ID";
      public static final String FORMAT = "FORMAT";
      public static final String EXPORT_OPERATION = "EXPORT_OPERATION";
      public static final String EXPORT_REPORT_OPERATION = "EXPORT_REPORT";
      public static final String GET_STATUS_OPERATION = "GET_STATUS";
      public static final String EXPORT_SCHEDULE_HISTORY = "EXPORT_HISTORY";
      public static final String EXPORT_STATUS = "EXPORT_STATUS";
      public static final String EXPORT_PASSWORD = "EXPORT_PASSWORD";
   }

   public static class ExportModes {
      public static final int POLICY_OVERVIEW_MODE = 0;
      public static final int CATEGORY_OVERVIEW_MODE = 1;
      public static final int GROUP_OVERVIEW_MODE = 2;
      public static final int INDIVIDUAL_REPORT_MODE = 3;
      public static final int ALL_OVERVIEW_MODE = 4;
      public static final int CATEGORY_OVERVIEW_ONLY_MODE = 5;
      public static final int SECURITY_POSTURE_SUMMARY_MODE = 6;
      public static final int SECURITY_POSTURE_SUMMARY_DETAILS_MODE = 7;
   }

   public static class ExportReportType {
      public static final String EXPORT_REPORT_TYPE = "EXPORT_TYPE";
      public static final String REPORT_DETAILS = "REPORT_DETAILS";
      public static final String REPORT_SUMMARY = "REPORT_SUMMARY";
   }

   public static class ExportTableNameConstants {
      public static final String EXPORT_SCHEDULE_CONFIGURATIONS = "ExportScheduleConfigurations";
      public static final String EXPORT_SCHEDULE_HISTORY = "ExportScheduleHistory";
   }

   public interface Extension {
      String FW_INSTALLED_EXTENSIONS_TABLE = "FwInstalledExtensions";
      String DISPLAY_NAME = "DISPLAY_NAME";
      String EXTENSION_ID = "EXTENSION_ID";
      String IS_EXTENSION = "IS_EXTENSION";
      String UID = "UID";
   }

   public interface FwComplianceVsInstalledExtension {
      String TABLE = "FwComplianceVsInstalledExtension";
      String UNIQUE_ID = "UNIQUE_ID";
      String POLICY_ID = "POLICY_ID";
      String EXTENSION_UID = "EXTENSION_UID";
      String POLICY_UUID = "POLICY_UUID";
      String ICON_FILE_NAME = "ICON_FILE_NAME";
   }

   public static enum OnDemandReportStatus {
      NOT_STARTED("ads.compliance.on_demand_report.not_started"),
      STARTED("ads.compliance.on_demand_report.started"),
      FAILED("ads.compliance.on_demand_report.failed"),
      COMPLETED("ads.compliance.on_demand_report.completed"),
      RUNNING("ads.compliance.on_demand_report.running");

      String message;

      private OnDemandReportStatus(String message) {
         this.message = message;
      }

      public String getMessageString() {
         return this.message;
      }

      public static ComplianceConstants.OnDemandReportStatus getOnDemandReportStatus(String value) {
         switch (value) {
            case "NOT_STARTED":
               return NOT_STARTED;
            case "COMPLETED":
               return COMPLETED;
            case "RUNNING":
               return RUNNING;
            case "STARTED":
               return STARTED;
            case "FAILED":
               return FAILED;
            default:
               return NOT_STARTED;
         }
      }
   }

   public static class ReportFieldConstants {
      public static final String REPORT_FIELDS = "REPORT_FIELDS";
      public static final String VISIBLE = "VISIBLE";
   }

   public static class RequestConstants {
      public static final String SELECTED_POLICY = "SELECTED_POLICY";
      public static final String GET_DATA_API_NAME = "GET_COMPLIANCE_DATA";
      public static final String COMPLIANCE_EXPORT_API_NAME = "COMPLIANCE_EXPORT";
      public static final String COMPLIANCE_REQUEST_OPERATION = "mTCall";
      public static final String STATUS_MSG = "STATUS_MESSAGE";
      public static final String STATUS = "STATUS";
      public static final String REQUEST_PARAMETER_NAME = "params";
      public static final String REST_API_REQUEST_PARAMETER_NAME = "request";
      public static final String INCLUDE_RESPONSE_HEADERS = "includeHeaders";
      public static final String IS_DATA_EXISTS = "DATA_EXISTS";
      public static final String RESPONSE_DATA = "RESPONSE_DATA";
      public static final String REPORT_LIST = "REPORT_LIST";
      public static final String GRAPH_DEFAULT_COLOR = "#47a6dc";
      public static final String GRAPH_DATA = "GRAPH_DATA";
      public static final String VIEW_FIELDS = "VIEW_FIELDS";
      public static final String GET_CRITERIA = "GET_CRITERIA";
      public static final String GET_ENABLED_REPORTS = "GET_ENABLED_REPORTS";
      public static final String COUNT = "COUNT";
      public static final String COLUMN = "COLUMN";
      public static final String COLUMNS = "COLUMNS";
      public static final String GET_GRAPH_DATA = "GET_GRAPH_DATA";
      public static final String DATE = "DATE";
      public static final String CRITERIA = "criteria";
      public static final String START_DATE = "startDate";
      public static final String END_DATE = "endDate";
      public static final String STARTFROM = "STARTFROM";
      public static final String LIMIT = "LIMIT";
      public static final String LINE_GRAPH_LINE_NAME = "DATA_NAME";
      public static final String LINE_GRAPH_XAXIS = "LINE_X_AXIS";
      public static final String LINE_GRAPH_VALUE = "LINE_GRAPH_RESPONSE";
      public static final String SELECTED_ELEMENTS = "SELECTED_ELEMENTS";
      public static final String IS_GRAPH_FORMAT_REQUIRED = "IS_GRAPH_FORMAT_REQUIRED";
      public static final String REST_API_REQUEST_PARAMETERS = "REST_API_REQUEST_PARAMETERS";
      public static final String REPORT_IDS = "REPORT_IDS";
      public static final String TAB_IDS = "TAB_IDS";
      public static final String ACTION = "ACTION";
      public static final String GET_ADDITIONAL_CRITERIA = "GET_ADDITIONAL_CRITERIA";
      public static final String TIMEZONE = "TIME_ZONE";
      public static final String USER_ID = "USER_ID";
      public static final String LOCALE = "LOCALE";
      public static final String GET_CRITERIA_SELECTION = "GET_CRITERIA_SELECTION";
      public static final String EXPORT_MODES = "EXPORT_MODES";
      public static final String GET_EXPORT_OVERVIEW_DATA = "GET_EXPORT_OVERVIEW_DATA";
      public static final String CUSTOM_MESSAGE = "CUSTOM_MESSAGE";
      public static final String IS_SCHEDULED = "IS_SCHEDULED";
      public static final String SELECTED_COMPONENT = "SELECTED_COMPONENT";
      public static final String PRODUCT_ID = "PRODUCT_ID";
      public static final String BUSINESS_HOUR_DETAILS = "BUSINESS_HOUR_DETAILS";
      public static final String DETAIL_REQUIRED = "DETAIL_REQUIRED";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String MTCALL_EXPORT_DATA = "exportData";
      public static final String MTCALL_GET_RULE_ANALYSIS_RESULTS = "getRuleAnalysisResults";
      public static final String MTCALL_COMPLIANCE_OVERVIEW_LEFT_PANE = "complianceOverviewLeftPane";
      public static final String MTCALL_RUN_ANALYSIS = "runAnalysis";
      public static final String GROUP_ID = "GROUP_ID";
   }

   public static class ResponseConstants {
      public static final String VALUE = "VALUE";
      public static final String REPORT_DATA = "REPORT_DATA";
      public static final String ROWS = "ROWS";
      public static final String KEY = "KEY";
      public static final String FIELD = "FIELD";
      public static final String GROUP_DATA = "GROUP_DATA";
      public static final String GROUP_ID = "GROUP_ID";
      public static final String GROUP_NAME = "GROUP_NAME";
      public static final String ELEMENTS = "ELEMENTS";
      public static final String ELEMENT_ID = "ELEMENT_ID";
      public static final String ELEMENT_BACKUP_ID = "ELEMENT_BACKUP_ID";
      public static final String ELEMENT_DISPLAY_NAME = "ELEMENT_DISPLAY_NAME";
      public static final String WARNINGS = "WARNINGS";
      public static final String ELEMENT_IMAGE = "ELEMENT_IMAGE";
      public static final String TOTAL_COUNT = "TOTAL_COUNT";
      public static final String SELECTED = "SELECTED";
      public static final String SELECTED_COUNT = "SELECTED_COUNT";
      public static final String SELECTED_ELEMENTS = "SELECTED_ELEMENTS";
      public static final String SELECTED_GROUPS = "SELECTED_GROUPS";
      public static final String CRITERIA_NAME = "CRITERIA_NAME";
      public static final String CRITERIA_FIELDS = "CRITERIA_FIELDS";
      public static final String ADDITIONAL_CRITERIA = "ADDITIONAL_CRITERIA";
      public static final String IS_ON_DEMAND_REPORT_GENERATED = "IS_ON_DEMAND_REPORT_GENERATED";
      public static final String CHECK_FOR_COMPLETION = "CHECK_FOR_COMPLETION";
      public static final String CHECK_INTERVAL = "CHECK_INTERVAL";
      public static final String GENERATE_NOW = "GENERATE_NOW";
      public static final String IS_ON_DEMAND_REPORT = "IS_ON_DEMAND_REPORT";
      public static final String REPORT_STATUS = "REPORT_STATUS";
      public static final String IS_REPORT_EXISTS = "IS_REPORT_EXISTS";
      public static final String REPORT_ID = "REPORT_ID";
      public static final String SERVER_VALUE = "SERVER_VALUE";
      public static final String CLIENT_VALUE = "CLIENT_VALUE";
      public static final String OVERWRITE_CRITERIA = "OVERWRITE_CRITERIA";
      public static final String SELECT_ALL_ELEMENTS = "SELECT_ALL_ELEMENTS";
      public static final String GROUP_DATA_REQUEST = "GROUP_DATA_REQUEST";
      public static final String DATA = "DATA";
      public static final String PERCENT = "PERCENT";
      public static final String PRODUCT_NAME = "PRODUCT_NAME";
      public static final String IS_SERVER_DOWN = "IS_SERVER_DOWN";
      public static final String ERROR_CODE = "ERROR_CODE";
      public static final String COLUMNS = "COLUMNS";
      public static final String COMPLIANCE_DETAILS = "COMPLIANCE_DETAILS";
      public static final String DETAILS = "DETAILS";
      public static final String COMPLIANCE_POLICIES = "COMPLIANCE_POLICIES";
      public static final String GAP_ANALYSIS_DETAILS = "GAP_ANALYSIS_DETAILS";
      public static final String ICON_DETAILS = "ICON_DETAILS";
      public static final String ICON_DATA = "ICON_DATA";
   }

   public static class ScheduleConstants {
      public static final String SCHEDULE_REQUEST_PARAMS = "SCHEDULE_REQUEST_PARAMS";
      public static final String SCHEDULE_ID = "SCHEDULE_ID";
   }

   public static class SourceDataConstants {
      public static final String HAS_SOURCE_DATA = "HAS_SOURCE_DATA";
      public static final String SOURCE_DATA = "SOURCE_DATA";
      public static final String SOURCE_DATA_HEADERS = "SOURCE_DATA_HEADERS";
      public static final String VIEW_DATA = "VIEWDATA";
   }
}
