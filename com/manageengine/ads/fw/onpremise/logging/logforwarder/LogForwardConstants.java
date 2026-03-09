package com.manageengine.ads.fw.onpremise.logging.logforwarder;

public class LogForwardConstants {
   public static final String HAS_FILTER = "HAS_FILTER";
   public static final String IS_ENABLED = "IS_ENABLED";
   public static final String STATUS = "STATUS";
   public static final String CONFIG_ID = "CONFIG_ID";
   public static final String FORWARDER_NAME = "FORWARDER_NAME";
   public static final String FORWARDER_CLASS = "FORWARDER_CLASS";
   public static final String HOST = "HOST";
   public static final String PORT = "PORT";
   public static final String IS_DEFAULT = "IS_DEFAULT";
   public static final String PARAM_NAME = "PARAM_NAME";
   public static final String PARAM_VALUE = "PARAM_VALUE";
   public static final String PARAMS = "PARAMS";
   public static final String CONFIG_TABLE_NAME = "ADSLogForwardConfig";
   public static final String CONFIG_PARAMS_TABLE_NAME = "ADSLogForwardConfigParams";
   public static final String TYPE = "TYPE";
   public static final String SAVE_AS_FILE = "SAVE_AS_FILE";
   public static final String DEFAULT_SYSLOG_FORWARDER = "com.manageengine.ads.fw.onpremise.logging.logforwarder.impl.SyslogForwarder";
   public static final String SYSLOG_FORWARDER_CLASS = "SYSLOG_FORWARDER_CLASS";
   public static final String SYSLOG_FORWARDER_NAME = "syslogForward";
   public static final String SYSLOG_TYPE = "syslog";
   public static final String HOST_NAME_SEPARATOR = "hostNameSeparator";
   public static final String VALUE_SUFFIX = "valueSuffix";
   public static final String KEY_PREFIX = "keyPrefix";
   public static final String SEVERITY = "severity";
   public static final String KEY_VALUE_SEPARATOR = "keyValueSeparator";
   public static final String VERSION = "version";
   public static final String PROTOCOL = "protocol";
   public static final String CATEGORIES = "CATEGORIES";
   public static final String DEFAULT_SPLUNK_FORWARDER = "com.manageengine.ads.fw.onpremise.logging.logforwarder.impl.SplunkForwarder";
   public static final String SPLUNK_FORWARDER_CLASS = "SPLUNK_FORWARDER_CLASS";
   public static final String SPLUNK_FORWARDER_NAME = "splunkForward";
   public static final String SPLUNK_TYPE = "splunk";
   public static final String AUTHENTICATION_TOKEN = "authenticationToken";
   public static final String IS_SSL_ENABLED = "SSLEnabled";
   public static final String IS_UPDATE = "IS_UPDATE";
   public static final String POST_URL = "postURL";
   public static final String CENTRALIZED_LOGFORWARD_CONFIG = "CENTRALIZED_LOGFORWARD_CONFIG";
   public static final String FEATURE_NAME = "FEATURE_NAME";
   public static final String ADSFEATURES_TABLE_NAME = "ADSFeatures";
   public static final String ADSPRODUCTS_TABLE_NAME = "ADSProducts";
   public static final String CONFIG_PARAMS = "CONFIG_PARAMS";
   public static final String PRODUCT_NAME = "PRODUCT_NAME";
   public static final String PRODUCT_ID = "PRODUCT_ID";
   public static final String IS_EMBER = "IS_EMBER";
   public static final String TAG_NAME = "TAG_NAME";
   public static final String DO_ENABLE = "DO_ENABLE";
   public static final String ACCESS_LOGS = "ACCESS_LOGS";
   public static final String DEBUG_LOGS = "DEBUG_LOGS";
   public static final String FORWARDERS = "FORWARDERS";
   public static final String LOGFORWARDER_WAIT_ON_SOCKET_ERROR = "LOGFORWARDER_WAIT_ON_SOCKET_ERROR";
   public static final String[] CONFIG_PARAMS_KEYS = new String[]{
      "valueSuffix",
      "hostNameSeparator",
      "postURL",
      "CATEGORIES",
      "version",
      "keyValueSeparator",
      "severity",
      "keyPrefix",
      "SSLEnabled",
      "authenticationToken",
      "protocol",
      "PRODUCT_NAME",
      "cefVersion",
      "cefDeviceVendor",
      "cefDeviceVersion",
      "cefDeviceEventClassId",
      "cefSeverity",
      "cefEventDescription"
   };
}
