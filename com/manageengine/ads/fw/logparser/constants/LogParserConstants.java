package com.manageengine.ads.fw.logparser.constants;

import java.util.Arrays;
import java.util.List;

public class LogParserConstants {
   public static final List<String> WINDOWS_SEVERITY_LIST = Arrays.asList("Error", "Warning", "Information", "Success", "Failure");
   public static final List<String> UNIX_SEVERITY_LIST = Arrays.asList("Emergency", "Alert", "Critical", "Error", "Warning", "Notice", "Information", "Debug");
   public static final List<String> SYS_LOG_FACILITY_LIST = Arrays.asList(
      "Kernel",
      "User",
      "Mail",
      "Daemon",
      "Auth",
      "Syslog",
      "Lpr",
      "News",
      "UUCP",
      "Clock",
      "Authpriv",
      "Ftp",
      "Ntp",
      "LogAudit",
      "LogAlert",
      "Cron",
      "Local0",
      "Local1",
      "Local2",
      "Local3",
      "Local4",
      "Local5",
      "Local6",
      "Local7"
   );
   public static final String NULL_VAL = "-";
   public static final String LOG_FORMATS = "ADSLogParserFormats";
   public static final String FORMAT_DETAILS = "ADSLogFormatDetails";
   public static final String PARSER_RULES = "ADSLogParserRules";
   public static final String PARSER_TYPE = "ADSLogParserRuleType";
   public static final String PARSER_LOCALE = "ADSLocaleDetails";
   public static final String PARSER_LOCALE_FORMAT_MAP = "ADSLogParserFormatVsLocale";
   public static final String ATTRIBUTES = "ADSLogParserAttributes";
   public static final String PARSER_APPLY_WHEN = "ADSLogParserRuleSettings";
}
