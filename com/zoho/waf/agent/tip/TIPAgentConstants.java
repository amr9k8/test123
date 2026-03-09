package com.zoho.waf.agent.tip;

import java.io.File;

public class TIPAgentConstants {
   public static final String TIP = "TIP";
   public static final String CROWD_STRIKE = "CROWD_STRIKE";
   public static final String CERT_IN = "CERT-IN";
   public static final String NCIIPC = "NCIIPC";
   public static final String RBI = "RBI";
   public static final String ZOHO = "ZOHO";
   public static final String BIN_FILE_EXTENSION = ".bin";
   public static final String ZIP_FILE_EXTENSION = ".zip";
   public static final String TIP_AGENT_ZIP = "tip_data.zip";
   public static final String TEMP_ZIP = "temp.zip";
   public static final String TEMP_BIN = "temp.bin";
   public static final String TEMP = "temp";
   public static final String CHECKSUM_EXTENSION = ".sha256";
   public static final String UNDERSCORE = "_";
   public static final String TIP_AGENT_DEFAULT_DIRECTORY_PATH = System.getProperty("user.home")
      + File.separator
      + "Zoho_WAF"
      + File.separator
      + "TIPAgent_Files"
      + File.separator;
   public static final String TIP_AGENT_TEMP_FILE = TIP_AGENT_DEFAULT_DIRECTORY_PATH + "temp.bin";
   public static final String APPSENSE_LOCAL_DOMAIN = "http://appsense.ct1.localzoho.com";
   public static final String FILE_DOWNLOADER_PATH = "/tipAgent/downloadIndicator?indicatorType=";
   public static final int TYPE_BYTE_SIZE = 1;
   public static final int CONFIDENCE_SCORE_BYTE_SIZE = 1;
   public static final String TIP_AGENT_BUCKET_NAME = "tip-agent-files";
   public static final String TIP_AGENT_DELIVERY_POINT_NAME = "tip-agent-files-dp";
   public static final String TIP_AGENT_ORIGIN_VIEW_NAME = "tip-agent-files-ov";
}
