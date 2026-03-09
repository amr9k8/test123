package com.zoho.waf.core.event;

public class EventConstant {
   public static enum EventField {
      NAME("NAME", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.COMMON, true),
      TYPE("TYPE", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.COMMON, true),
      SCORE("SCORE", EventConstant.EventFieldType.INTEGER, EventConstant.EventFieldContext.COMMON, true),
      SEVERITY("SEVERITY", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.COMMON, true),
      CREATED_TIME("CREATED_TIME", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.COMMON),
      HOST_IP_ADDRESS("HOST_IP_ADDRESS", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.COMMON),
      RULE_NAME("RULE_NAME", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.COMMON, true),
      RULE_ID("RULE_ID", EventConstant.EventFieldType.LONG, EventConstant.EventFieldContext.COMMON, true),
      POLICY_ID("POLICY_ID", EventConstant.EventFieldType.LONG, EventConstant.EventFieldContext.COMMON, true),
      LOG_SERVICE_NAME("LOG_SERVICE_NAME", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.COMMON, true),
      SERVICE_NAME("SERVICE", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.COMMON, true),
      SOURCE("SOURCE", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.COMMON, true),
      APP_API_ID("APP_API_ID", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.API, true),
      PROTOCOL("PROTOCOL", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.API, true),
      PATH("PATH", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.HTTP_REQUEST, true),
      ACTION_PARAM_NAME("ACTION_PARAM_NAME", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.API, true),
      ACTION_PARAM_VALUE("ACTION_PARAM_VALUE", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.API, true),
      METHOD("METHOD", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.HTTP_REQUEST, true),
      STATUS("STATUS", EventConstant.EventFieldType.INTEGER, EventConstant.EventFieldContext.HTTP_REQUEST, true),
      REMOTE_IP("REMOTE_IP", EventConstant.EventFieldType.IP, EventConstant.EventFieldContext.HTTP_REQUEST, true, null, true),
      PARAMS("PARAMS", EventConstant.EventFieldType.JSON_ARRAY, EventConstant.EventFieldContext.HTTP_REQUEST),
      USER_AGENT("USER_AGENT", EventConstant.EventFieldType.USER_AGENT, EventConstant.EventFieldContext.HTTP_REQUEST, true, null, true),
      REFERER("REFERER", EventConstant.EventFieldType.URL, EventConstant.EventFieldContext.HTTP_REQUEST, false, null, true),
      HOST("HOST", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.HTTP_REQUEST, true),
      FILES("FILES", EventConstant.EventFieldType.JSON_ARRAY, EventConstant.EventFieldContext.HTTP_REQUEST, false),
      REMOTE_IP_COUNTRY("_R_REMOTE_IP_COUNTRY", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.HTTP_REQUEST, true, REMOTE_IP),
      REMOTE_IP_TYPE("_R_REMOTE_IP_TYPE", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.HTTP_REQUEST, true, REMOTE_IP),
      REQUEST_HEADERS("REQUEST_HEADERS", EventConstant.EventFieldType.JSON_ARRAY, EventConstant.EventFieldContext.HTTP_REQUEST),
      RESPONSE_HEADERS("RESPONSE_HEADERS", EventConstant.EventFieldType.JSON_ARRAY, EventConstant.EventFieldContext.HTTP_REQUEST),
      USER_AGENT_TYPE("_R_USER_AGENT_TYPE", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.HTTP_REQUEST, true, USER_AGENT),
      USET_AGENT_JSON("_R_USER_AGENT_JSON", EventConstant.EventFieldType.JSON_OBJECT, EventConstant.EventFieldContext.HTTP_REQUEST, false, USER_AGENT),
      ZAID("ZAID", EventConstant.EventFieldType.LONG, EventConstant.EventFieldContext.HTTP_REQUEST, true),
      ZOID("ZOID", EventConstant.EventFieldType.LONG, EventConstant.EventFieldContext.HTTP_REQUEST, true),
      ZUID("ZUID", EventConstant.EventFieldType.USER, EventConstant.EventFieldContext.HTTP_REQUEST, true, null, true),
      WAF_STATUS("_C_ZSEC_WAF_STATUS", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.HTTP_REQUEST, true),
      ZL_HOST("EVENT_HOST", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.HTTP_REQUEST, true),
      ZL_GROUP_NAME("EVENT_GROUP_NAME", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.HTTP_REQUEST, true),
      REQ_ID("REQ_ID", EventConstant.EventFieldType.LONG, EventConstant.EventFieldContext.HTTP_REQUEST),
      ZL_TIMESTAMP("_ZL_TIMESTAMP", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.HTTP_REQUEST),
      REQUEST_URI("REQUEST_URI", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.HTTP_REQUEST),
      INPUT_KEY("INPUT_KEY", EventConstant.EventFieldType.JSON_OBJECT, EventConstant.EventFieldContext.COUNT),
      INPUT_KEY_HASH("INPUT_KEY_HASH", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.COUNT),
      INPUT_KEY_COMPONENT("INPUT_KEY_COMPONENT", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.COUNT),
      COUNT("COUNT", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.COUNT),
      START_TIME("START_TIME", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.COUNT),
      START_TIME_IN_MILLI("START_TIME_IN_MILLI", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.COUNT),
      TIME_FRAME("TIME_FRAME", EventConstant.EventFieldType.LONG, EventConstant.EventFieldContext.COUNT),
      SCOPE("SCOPE", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.COUNT),
      CONFIDENCE("CONFIDENCE", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.PHISHING),
      RESULT("RESULT", EventConstant.EventFieldType.JSON_OBJECT, EventConstant.EventFieldContext.PHISHING),
      REQUEST_URL("REQUEST_URL", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.SQUID_PROXY),
      REQUEST_METHOD("METHOD", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.SQUID_PROXY),
      SERVER_IP("SERVERIP", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.SQUID_PROXY),
      USERNAME("USERNAME", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.SQUID_PROXY),
      SOURCE_IP("SRCIP", EventConstant.EventFieldType.IP, EventConstant.EventFieldContext.FORTI_TRAFFIC),
      DESTINATION_IP("DSTIP", EventConstant.EventFieldType.IP, EventConstant.EventFieldContext.FORTI_TRAFFIC),
      SOURCE_PORT("SRCPORT", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.FORTI_TRAFFIC),
      DESTINATION_PORT("DSTPORT", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.FORTI_TRAFFIC),
      TRAFFIC_ALLOWED("TRAFFIC_ALLOWED", EventConstant.EventFieldType.BOOLEAN, EventConstant.EventFieldContext.FORTI_TRAFFIC),
      TRANDISP("TRANDISP", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.FORTI_TRAFFIC),
      QUERY("QUERY", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.DNS_QUERY),
      RECORD_TYPE("RECORDTYPE", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.DNS_QUERY),
      DNS("DNS", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.DNS_QUERY),
      CLIENT_IP("CLIENTIP", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.DNS_QUERY),
      ATTACK("ATTACK", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.ATTACK),
      ATTACK_PAYLOAD("ATTACK_PAYLOAD", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.ATTACK),
      ATTACK_PAYLOAD_CARRIER("ATTACK_PAYLOAD_CARRIER", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.ATTACK),
      ATTACK_BLOCKED("ATTACK_BLOCKED", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.ATTACK),
      RESOURCE_TYPE("RESOURCE_TYPE", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.RESOURCE),
      RESOURCE_ACCESS_STATUS("RESOURCE_ACCESS_STATUS", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.RESOURCE),
      RESOURCE_ACCESS_ERROR("RESOURCE_ACCESS_ERROR", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.RESOURCE),
      DB_QUERY("DB_QUERY", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.RESOURCE),
      DB_ERROR_CODE("DB_ERROR_CODE", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.RESOURCE),
      FILE_PATH("FILE_PATH", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.RESOURCE),
      API_URL("API_URL", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.RESOURCE),
      REPORTING_SOURCE("REPORTING_SOURCE", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.COMMON),
      REPORTING_SOURCES("REPORTING_SOURCES", EventConstant.EventFieldType.JSON_ARRAY, EventConstant.EventFieldContext.COMMON),
      CONFIDENCE_SCORE("CONFIDENCE_SCORE", EventConstant.EventFieldType.INTEGER, EventConstant.EventFieldContext.COMMON),
      TRAFFIC_TYPE("TRAFFIC_TYPE", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.COMMON),
      CALL_STATUS("CALL_STATUS", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.CALL),
      CALL_ERROR("CALL_ERROR", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.CALL),
      OS_COMMAND("OS_COMMAND", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.OS_COMMAND_EXECUTION),
      CODE("CODE", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.CODE_EXECUTION),
      PREDICTION("PREDICTION", EventConstant.EventFieldType.STRING, EventConstant.EventFieldContext.COMMON);

      private String name;
      private EventConstant.EventFieldType[] type;
      private EventConstant.EventFieldContext[] context;
      private Boolean isGroupBy;
      private Boolean isResolvable;
      private EventConstant.EventField parentField;

      private EventField(String name, EventConstant.EventFieldType type, EventConstant.EventFieldContext context) {
         this(name, new EventConstant.EventFieldType[]{type}, new EventConstant.EventFieldContext[]{context}, false, null);
      }

      private EventField(String name, EventConstant.EventFieldType type, EventConstant.EventFieldContext context, boolean isGroupBy) {
         this(name, new EventConstant.EventFieldType[]{type}, new EventConstant.EventFieldContext[]{context}, isGroupBy, null);
      }

      private EventField(
         String name, EventConstant.EventFieldType type, EventConstant.EventFieldContext context, boolean isGroupBy, EventConstant.EventField parentField
      ) {
         this(name, new EventConstant.EventFieldType[]{type}, new EventConstant.EventFieldContext[]{context}, isGroupBy, parentField, false);
      }

      private EventField(
         String name,
         EventConstant.EventFieldType type,
         EventConstant.EventFieldContext context,
         boolean isGroupBy,
         EventConstant.EventField parentField,
         boolean isResolvable
      ) {
         this(name, new EventConstant.EventFieldType[]{type}, new EventConstant.EventFieldContext[]{context}, isGroupBy, parentField, isResolvable);
      }

      private EventField(String name, EventConstant.EventFieldType[] type, EventConstant.EventFieldContext[] context) {
         this(name, type, context, false, null, false);
      }

      private EventField(String name, EventConstant.EventFieldType[] type, EventConstant.EventFieldContext[] context, boolean isGroupBy) {
         this(name, type, context, isGroupBy, null);
      }

      private EventField(
         String name, EventConstant.EventFieldType[] type, EventConstant.EventFieldContext[] context, boolean isGroupBy, EventConstant.EventField parentField
      ) {
         this(name, type, context, isGroupBy, parentField, false);
      }

      private EventField(
         String name,
         EventConstant.EventFieldType[] type,
         EventConstant.EventFieldContext[] context,
         boolean isGroupBy,
         EventConstant.EventField parentField,
         boolean isResolvable
      ) {
         this.name = name;
         this.type = type;
         this.context = context;
         this.isGroupBy = isGroupBy;
         this.parentField = parentField;
         this.isResolvable = isResolvable;
      }

      public String getName() {
         return this.name == null ? this.name() : this.name;
      }

      public EventConstant.EventFieldType[] getType() {
         return this.type;
      }

      public EventConstant.EventField getParentField() {
         return this.parentField;
      }

      public EventConstant.EventFieldContext[] getContext() {
         return this.context;
      }

      public Boolean getIsGroupBy() {
         return this.isGroupBy;
      }

      public Boolean getIsResolvable() {
         return this.isResolvable;
      }

      // $VF: synthetic method
      private static EventConstant.EventField[] $values() {
         return new EventConstant.EventField[]{
            NAME,
            TYPE,
            SCORE,
            SEVERITY,
            CREATED_TIME,
            HOST_IP_ADDRESS,
            RULE_NAME,
            RULE_ID,
            POLICY_ID,
            LOG_SERVICE_NAME,
            SERVICE_NAME,
            SOURCE,
            APP_API_ID,
            PROTOCOL,
            PATH,
            ACTION_PARAM_NAME,
            ACTION_PARAM_VALUE,
            METHOD,
            STATUS,
            REMOTE_IP,
            PARAMS,
            USER_AGENT,
            REFERER,
            HOST,
            FILES,
            REMOTE_IP_COUNTRY,
            REMOTE_IP_TYPE,
            REQUEST_HEADERS,
            RESPONSE_HEADERS,
            USER_AGENT_TYPE,
            USET_AGENT_JSON,
            ZAID,
            ZOID,
            ZUID,
            WAF_STATUS,
            ZL_HOST,
            ZL_GROUP_NAME,
            REQ_ID,
            ZL_TIMESTAMP,
            REQUEST_URI,
            INPUT_KEY,
            INPUT_KEY_HASH,
            INPUT_KEY_COMPONENT,
            COUNT,
            START_TIME,
            START_TIME_IN_MILLI,
            TIME_FRAME,
            SCOPE,
            CONFIDENCE,
            RESULT,
            REQUEST_URL,
            REQUEST_METHOD,
            SERVER_IP,
            USERNAME,
            SOURCE_IP,
            DESTINATION_IP,
            SOURCE_PORT,
            DESTINATION_PORT,
            TRAFFIC_ALLOWED,
            TRANDISP,
            QUERY,
            RECORD_TYPE,
            DNS,
            CLIENT_IP,
            ATTACK,
            ATTACK_PAYLOAD,
            ATTACK_PAYLOAD_CARRIER,
            ATTACK_BLOCKED,
            RESOURCE_TYPE,
            RESOURCE_ACCESS_STATUS,
            RESOURCE_ACCESS_ERROR,
            DB_QUERY,
            DB_ERROR_CODE,
            FILE_PATH,
            API_URL,
            REPORTING_SOURCE,
            REPORTING_SOURCES,
            CONFIDENCE_SCORE,
            TRAFFIC_TYPE,
            CALL_STATUS,
            CALL_ERROR,
            OS_COMMAND,
            CODE,
            PREDICTION
         };
      }
   }

   public static enum EventFieldContext {
      COMMON,
      API,
      HTTP_REQUEST,
      COUNT,
      PHISHING,
      SQUID_PROXY,
      FORTI_TRAFFIC,
      DNS_QUERY,
      RESOURCE,
      ATTACK,
      CALL,
      OS_COMMAND_EXECUTION,
      CODE_EXECUTION;

      // $VF: synthetic method
      private static EventConstant.EventFieldContext[] $values() {
         return new EventConstant.EventFieldContext[]{
            COMMON, API, HTTP_REQUEST, COUNT, PHISHING, SQUID_PROXY, FORTI_TRAFFIC, DNS_QUERY, RESOURCE, ATTACK, CALL, OS_COMMAND_EXECUTION, CODE_EXECUTION
         };
      }
   }

   public static enum EventFieldType {
      STRING,
      BOOLEAN,
      LONG,
      INTEGER,
      IP,
      URL,
      USER_AGENT,
      USER,
      JSON_OBJECT,
      JSON_ARRAY;

      // $VF: synthetic method
      private static EventConstant.EventFieldType[] $values() {
         return new EventConstant.EventFieldType[]{STRING, BOOLEAN, LONG, INTEGER, IP, URL, USER_AGENT, USER, JSON_OBJECT, JSON_ARRAY};
      }
   }

   public static enum TRAFFIC_TYPE {
      INGRESS,
      EGRESS;

      // $VF: synthetic method
      private static EventConstant.TRAFFIC_TYPE[] $values() {
         return new EventConstant.TRAFFIC_TYPE[]{INGRESS, EGRESS};
      }
   }
}
