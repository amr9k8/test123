package com.manageengine.ads.fw.common.compliance.analyzer.constants;

public class ComplianceAnalyzerTableNameConstants {
   public static final class COMPLIANCEPOLICYACT {
      public static final String TABLE = "CompliancePolicyAct";
      public static final String POLICY_ID = "POLICY_ID";
      public static final String ACT_ID = "ACT_ID";
      public static final String PRIORITY_ID = "PRIORITY_ID";
      public static final String ACT_NAME = "ACT_NAME";
      public static final String DESCRIPTION = "DESCRIPTION";
   }

   public static final class FWCOMPLIANCEACTVERIFICATIONMODES {
      public static final String TABLE = "FwComplianceActVerificationModes";
      public static final String MODE_ID = "MODE_ID";
      public static final String NAME = "NAME";
   }

   public static final class FWCOMPLIANCEACTVSMODE {
      public static final String TABLE = "FwComplianceActVsMode";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String ACT_ID = "ACT_ID";
      public static final String MODE_ID = "MODE_ID";
   }

   public static final class FWCOMPLIANCEACTVSPRODUCTS {
      public static final String TABLE = "FwComplianceActVsProducts";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String ACT_ID = "ACT_ID";
      public static final String PRODUCT_ID = "PRODUCT_ID";
   }

   public static final class FWCOMPLIANCEACTVSRULES {
      public static final String TABLE = "FwComplianceActVsRules";
      public static final String RULE_ID = "RULE_ID";
      public static final String ACT_ID = "ACT_ID";
   }

   public static final class FWCOMPLIANCEANALYSISSCHEDULECONFIGURATION {
      public static final String TABLE = "FWComplianceAnalysisScheduleConfiguration";
      public static final String CONFIGURATION_ID = "CONFIGURATION_ID";
      public static final String COMPLIANCE_POLICY_ID = "COMPLIANCE_POLICY_ID";
      public static final String SCHEDULE_ID = "SCHEDULE_ID";
   }

   public static final class FWCOMPLIANCEDOCUMENTS {
      public static final String TABLE = "FwComplianceDocuments";
      public static final String DOCUMENT_ID = "DOCUMENT_ID";
      public static final String FILE_NAME = "FILE_NAME";
      public static final String UPLOADED_FILE_NAME = "UPLOADED_FILE_NAME";
      public static final String ACT_ID = "ACT_ID";
   }

   public static final class FWCOMPLIANCEPOLICY {
      public static final String TABLE = "CompliancePolicy";
      public static final String POLICY_ID = "POLICY_ID";
      public static final String LAYOUT_ID = "LAYOUT_ID";
      public static final String ICON_CLASS_NAME = "ICON_CLASS_NAME";
      public static final String DESCRIPTION = "DESCRIPTION";
   }

   public static final class FWCOMPLIANCEPOLICYCRITERIAVSSCHEDULE {
      public static final String TABLE = "FwCompliancePolicyCriteriaVsSchedule";
      public static final String SCHEDULE_ID = "SCHEDULE_ID";
      public static final String RULE_ID = "RULE_ID";
      public static final String POLICY_VS_CRITERIA_ID = "POLICY_VS_CRITERIA_ID";
   }

   public static final class FWCOMPLIANCEPOLICYVSCRITERIA {
      public static final String TABLE = "FwCompliancePolicyVsCriteria";
      public static final String MAP_ID = "MAP_ID";
      public static final String CRITERIA_ID = "CRITERIA_ID";
      public static final String POLICY_ID = "POLICY_ID";
   }

   public static final class FWCOMPLIANCERULEPARAMMAPPING {
      public static final String TABLE = "FwComplianceRuleParamMapping";
      public static final String MAP_ID = "MAP_ID";
      public static final String RULE_ID = "RULE_ID";
      public static final String POLICY_ID = "POLICY_ID";
      public static final String PARAM_ID = "PARAM_ID";
      public static final String PARAM_VALUE = "PARAM_VALUE";
      public static final String DEFAULT_VALUE = "DEFAULT_VALUE";
      public static final String IS_VIEW = "IS_VIEW";
   }

   public static final class FWCOMPLIANCERULEPARAMS {
      public static final String TABLE = "FwComplianceRuleParams";
      public static final String PARAM_ID = "PARAM_ID";
      public static final String PARAM_NAME = "PARAM_NAME";
      public static final String PARAM_TYPE = "PARAM_TYPE";
   }

   public static final class FWCOMPLIANCERULEPOLICYVSCOLUMNMAPPING {
      public static final String TABLE = "FwComplianceRulePolicyVsColumnMapping";
      public static final String MAP_ID = "MAP_ID";
      public static final String RULE_VS_POLICY_MAP_ID = "RULE_VS_POLICY_MAP_ID";
      public static final String COLUMN_NAME = "COLUMN_NAME";
   }

   public static final class FWCOMPLIANCERULERESULTDETAILS {
      public static final String TABLE = "FwComplianceRuleResultDetails";
      public static final String RESULT_DATA_ID = "RESULT_DATA_ID";
      public static final String RESULT_ID = "RESULT_ID";
      public static final String STATUS = "STATUS";
      public static final String OBJECT = "OBJECT";
   }

   public static final class FWCOMPLIANCERULERESULTS {
      public static final String TABLE = "FwComplianceRuleResults";
      public static final String RESULT_ID = "RESULT_ID";
      public static final String RULE_ID = "RULE_ID";
      public static final String RESULT_STATUS = "RESULT_STATUS";
      public static final String SOURCE = "SOURCE";
   }

   public static final class FWCOMPLIANCERULES {
      public static final String TABLE = "FwComplianceRules";
      public static final String RULE_ID = "RULE_ID";
      public static final String RULE_NAME = "RULE_NAME";
      public static final String RULE_ANALYZER_CLASS = "RULE_ANALYZER_CLASS";
      public static final String TAB_ID = "TAB_ID";
      public static final String CRITERIA = "CRITERIA_NAME";
   }

   public static final class FWCOMPLIANCERULESCHEDULEHISTORY {
      public static final String TABLE = "FwComplianceRuleScheduleHistory";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String POLICY_ID = "POLICY_ID";
      public static final String SCHEDULE_ID = "SCHEDULE_ID";
      public static final String START_TIME = "START_TIME";
      public static final String END_TIME = "END_TIME";
      public static final String STATUS = "STATUS";
   }

   public static final class FWCOMPLIANCERULESCHEDULES {
      public static final String TABLE = "FwComplianceRuleSchedules";
      public static final String SCHEDULE_ID = "SCHEDULE_ID";
      public static final String PRIORITY_ID = "PRIORITY_ID";
      public static final String SCHEDULE_NAME = "SCHEDULE_NAME";
      public static final String SCHEDULE_CLASS = "SCHEDULE_CLASS";
   }

   public static final class FWCOMPLIANCERULESVSPOLICYCRITERIA {
      public static final String TABLE = "FwComplianceRulesVsPolicyCriteria";
      public static final String MAP_ID = "MAP_ID";
      public static final String POLICY_VS_CRITERIA_ID = "POLICY_VS_CRITERIA_ID";
      public static final String RULE_ID = "RULE_ID";
      public static final String RULE_CRITERIA_ANALYZER_CLASS = "RULE_CRITERIA_ANALYZER_CLASS";
   }

   public static final class FWCOMPLIANCERULEVSPOLICY {
      public static final String TABLE = "FwComplianceRuleVsPolicy";
      public static final String MAP_ID = "MAP_ID";
      public static final String RESPONSE_TYPE = "RESPONSE_TYPE";
      public static final String RULE_ID = "RULE_ID";
      public static final String POLICY_ID = "POLICY_ID";
   }

   public static final class FWCUSTOMCOMPLIANCEPOLICYVSRULES {
      public static final String TABLE = "FwCustomCompliancePolicyVsRules";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String RULE_ID = "RULE_ID";
      public static final String POLICY_ID = "POLICY_ID";
   }

   public static final class FWLINUXRULEEXECUTIONRESULTS {
      public static final String TABLE = "FwLinuxRuleExecutionResults";
      public static final String HOST_ID = "HOST_ID";
      public static final String HOST_NAME = "HOST_NAME";
      public static final String RULE_NAME = "RULE_NAME";
      public static final String RULE_VALUE = "RULE_VALUE";
      public static final String STATUS_MESSAGE = "STATUS_MESSAGE";
   }

   public static class FWRULEVSCLASSMAPPING {
      public static final String TABLE = "FwRuleVsClassMapping";
      public static final String RULE_NAME = "RULE_NAME";
      public static final String ANALYZER_CLASS_NAME = "ANALYZER_CLASS_NAME";
   }

   public static final class FWSOURCECRITERIA {
      public static final String TABLE = "FwSourceCriteria";
      public static final String CRITERIA_ID = "CRITERIA_ID";
      public static final String CRITERIA_NAME = "CRITERIA_NAME";
      public static final String PRODUCT_ID = "PRODUCT_ID";
   }

   public static final class FwCompliancePolicyResults {
      public static final String TABLE = "FwCompliancePolicyResults";
      public static final String UNIQUE_ID = "UNIQUE_ID";
      public static final String POLICY_ID = "POLICY_ID";
      public static final String PERCENTAGE = "PERCENTAGE";
   }

   public static class POLICY_VS_UNIQUE_NAME {
      public static final String TABLE = "FWCompliancePolicyVsUniqueName";
      public static final String POLICY_ID = "POLICY_ID";
      public static final String UNIQUE_NAME = "UNIQUE_NAME";
   }
}
