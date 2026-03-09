package com.adventnet.iam.security;

import com.zoho.waf.util.StringUtil;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileNotFoundException;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.http.Cookie;
import org.json.JSONException;
import org.json.JSONObject;
import ua_parser.Client;
import ua_parser.Parser;

public class UserAgent {
   private static final Logger LOGGER = Logger.getLogger(UserAgent.class.getName());
   public static final String OTHER = "Other";
   private static final Map<String, Pattern> DEVICEPATTERNS = new HashMap<>(3);
   private Client client;
   private String deviceType;
   private boolean isCustomUserAgentChecked = false;
   private String userAgentStr = null;
   private String browserName = null;
   private int browserMajorVersion = -1;
   private int browserMinorVersion = -1;
   private int browserPatchVersion = -1;
   static Parser userAgentParser = null;
   private static final Pattern MAC_EMBEDDED_BROWSER_PATTERN = Pattern.compile(
      "^Mozilla\\/[\\.\\d]+ \\(Macintosh;.*Mac OS X [_\\d]+\\) AppleWebKit\\/[\\.\\d]+ \\(KHTML, like Gecko\\)$"
   );
   private static final Pattern CHROMIUM_BASED_BROWSER_PATTERN = Pattern.compile("Chrom(e|ium)");
   private static final Pattern CHROMIUM_BROWSER_VERSION_PATTERN = Pattern.compile("Chrom[^ \\/]+\\/(\\d+)[\\.\\d]* ");
   private static final Pattern CUSTOM_UA_PATTERN = Pattern.compile("(ZOHO_APP_[\\w]+)\\/(\\d+).(\\d+).?(\\d+)?");

   public UserAgent(String userAgentString) {
      this((SecurityRequestWrapper)SecurityUtil.getCurrentRequest(), userAgentString);
   }

   public UserAgent(SecurityRequestWrapper request, String userAgentString) {
      if (request != null) {
         userAgentString = userAgentString == null ? request.getHeader("User-Agent") : userAgentString;
         Cookie[] cookies = request.getCookies();
         if (cookies != null) {
            for (Cookie cookie : cookies) {
               if ("_zwaf_ua".equals(cookie.getName()) && SecurityUtil.isValid(cookie.getValue())) {
                  this.browserName = cookie.getValue();
                  break;
               }
            }
         }
      }

      if (SecurityUtil.isValid(userAgentString)) {
         this.userAgentStr = userAgentString;
         this.client = userAgentParser.parse(userAgentString);
         this.deviceType = this.getDeviceType(this.getDeviceName(), userAgentString);
      } else {
         LOGGER.log(Level.SEVERE, "Either request or UserAgent string should not be null");
         throw new IAMSecurityException("INVALID_ARGUMENT(S)_PASSED");
      }
   }

   public String getDeviceName() {
      return this.client.device.family;
   }

   public String getOsName() {
      return this.client.os.family;
   }

   public int getOsMajorVersion() {
      return this.getVersion(this.client.os.major);
   }

   public int getOsMinorVersion() {
      return this.getVersion(this.client.os.minor);
   }

   public String getBrowserName() {
      if (this.browserName == null && !this.isCustomUserAgentChecked) {
         this.setCustomUserAgentDetails();
      }

      return this.browserName;
   }

   public int getBrowserMajorVersion() {
      if (!this.isCustomUserAgentChecked) {
         this.setCustomUserAgentDetails();
      }

      return this.browserMajorVersion;
   }

   public int getBrowserMinorVersion() {
      if (!this.isCustomUserAgentChecked) {
         this.setCustomUserAgentDetails();
      }

      return this.browserMinorVersion;
   }

   public int getBrowserPatchVersion() {
      if (!this.isCustomUserAgentChecked) {
         this.setCustomUserAgentDetails();
      }

      return this.browserPatchVersion;
   }

   private void setCustomUserAgentDetails() {
      if (this.userAgentStr.contains("ZOHO_APP_")) {
         Matcher matcher = CUSTOM_UA_PATTERN.matcher(this.userAgentStr);
         if (matcher.find()) {
            this.browserName = matcher.group(1).substring(9);
            this.browserMajorVersion = this.getVersion(matcher.group(2));
            this.browserMinorVersion = this.getVersion(matcher.group(3));
            String patchVersion = matcher.group(4);
            if (patchVersion != null) {
               this.browserPatchVersion = this.getVersion(patchVersion);
            }
         } else {
            this.browserName = "Other";
         }
      } else {
         this.browserName = this.client.userAgent.family;
         this.browserMajorVersion = this.getVersion(this.client.userAgent.major);
         this.browserMinorVersion = this.getVersion(this.client.userAgent.minor);
         this.browserPatchVersion = this.getVersion(this.client.userAgent.patch);
      }

      this.isCustomUserAgentChecked = true;
   }

   protected String getOriginalBrowserName() {
      return this.client.userAgent.family;
   }

   protected int getOriginalBrowserMajorVersion() {
      return this.getVersion(this.client.userAgent.major);
   }

   protected int getOriginalBrowserMinorVersion() {
      return this.getVersion(this.client.userAgent.minor);
   }

   protected int getOriginalBrowserPatchVersion() {
      return this.getVersion(this.client.userAgent.patch);
   }

   public String getDeviceType() {
      return this.deviceType;
   }

   private String getDeviceType(String deviceName, String userAgent) {
      UserAgent.DeviceType[] deviceTypes = UserAgent.DeviceType.values();

      for (UserAgent.DeviceType deviceType : deviceTypes) {
         Pattern deviceTypePattern = getPattern(deviceType);
         if (deviceTypePattern != null && SecurityUtil.matchPattern(StringUtil.toLowerCase(deviceName), deviceTypePattern)) {
            return deviceType.getValue();
         }
      }

      if (userAgent.contains("Android")) {
         return userAgent.contains("Mobile") ? UserAgent.DeviceType.MOBILE.getValue() : UserAgent.DeviceType.TABLET.getValue();
      } else {
         return "Other";
      }
   }

   private static Pattern getPattern(UserAgent.DeviceType type) {
      return DEVICEPATTERNS.get(type.value);
   }

   boolean isAllowedBrowserAndVersion(String browserName, int majorVersion) {
      return browserName == null ? false : browserName.equals(this.getOriginalBrowserName()) && this.getOriginalBrowserMajorVersion() >= majorVersion;
   }

   boolean isEqualsOSAndVersion(String osName, int majorVersion, int minorVersion) {
      if (osName == null) {
         return false;
      } else {
         boolean isMajorMatched = osName.equalsIgnoreCase(this.getOsName()) && this.getOsMajorVersion() == majorVersion;
         return minorVersion == -1 ? isMajorMatched : isMajorMatched && this.getOsMinorVersion() == minorVersion;
      }
   }

   public boolean isAtleastAllowedBrowserAndVersion(int major, int minor, int patch) {
      if (this.getBrowserMajorVersion() != major) {
         return this.getBrowserMajorVersion() > major;
      } else {
         return this.getBrowserMinorVersion() != minor ? this.getBrowserMinorVersion() > minor : this.getBrowserPatchVersion() >= patch;
      }
   }

   @Override
   public String toString() {
      StringBuilder out = new StringBuilder(100);
      out.append("{ browser: { name :  ");
      out.append(this.getBrowserName());
      out.append(',').append("version : ").append(this.getBrowserMajorVersion());
      out.append('/').append(this.getBrowserMinorVersion());
      out.append("},").append("os : {");
      out.append("name : ").append(this.getOsName());
      out.append(",version:").append(this.getOsMajorVersion());
      out.append('/').append(this.getOsMinorVersion()).append("},");
      out.append("device:{ ").append("name : ").append(this.getDeviceName());
      out.append(',').append("type : ").append(this.getDeviceType());
      out.append('}');
      return out.toString();
   }

   public JSONObject getParsedObj() throws JSONException {
      JSONObject result = new JSONObject();
      JSONObject osObj = new JSONObject();
      osObj.put("MajorVersion", this.getOsMajorVersion());
      osObj.put("MinorVersion", this.getOsMinorVersion());
      osObj.put("Name", this.getOsName());
      result.put("OS", osObj);
      JSONObject deviceObj = new JSONObject();
      deviceObj.put("Type", this.getDeviceType());
      deviceObj.put("Name", this.getDeviceName());
      result.put("Device", deviceObj);
      JSONObject browserObj = new JSONObject();
      browserObj.put("MajorVersion", this.getBrowserMajorVersion());
      browserObj.put("MinorVersion", this.getBrowserMinorVersion());
      browserObj.put("Name", this.getBrowserName());
      result.put("Browser", browserObj);
      JSONObject originalBrowserObj = new JSONObject();
      originalBrowserObj.put("MajorVersion", this.getOriginalBrowserMajorVersion());
      originalBrowserObj.put("MinorVersion", this.getOriginalBrowserMinorVersion());
      originalBrowserObj.put("Name", this.getOriginalBrowserName());
      result.put("Original Browser", originalBrowserObj);
      return result;
   }

   private int getVersion(String val) {
      int version = -1;

      try {
         version = Integer.valueOf(val);
      } catch (NumberFormatException var4) {
         LOGGER.fine("Invalid number : " + val + " Reason : " + var4.getMessage());
      }

      return version;
   }

   String getUserAgentString() {
      return this.userAgentStr;
   }

   public boolean isSameSiteNoneIncompatibleClient() {
      return this.hasWebKitSameSiteBug() || this.dropsUnrecognizedSameSiteCookies();
   }

   private boolean hasWebKitSameSiteBug() {
      return this.isEqualsOSAndVersion("iOS", 12, -1)
         ? true
         : this.isEqualsOSAndVersion("Mac OS X", 10, 14) && ("Safari".equalsIgnoreCase(this.getBrowserName()) || this.isMacEmbeddedBrowser());
   }

   private boolean isMacEmbeddedBrowser() {
      return MAC_EMBEDDED_BROWSER_PATTERN.matcher(this.userAgentStr).find();
   }

   private boolean dropsUnrecognizedSameSiteCookies() {
      return "UC Browser".equalsIgnoreCase(this.getBrowserName()) && !this.isAtleastAllowedBrowserAndVersion(12, 13, 2)
         ? true
         : this.isChromiumBased() && this.isChromiumVersionAtLeast(51) && !this.isChromiumVersionAtLeast(67);
   }

   private boolean isChromiumBased() {
      return CHROMIUM_BASED_BROWSER_PATTERN.matcher(this.userAgentStr).find();
   }

   private boolean isChromiumVersionAtLeast(int major) {
      Matcher matcher = CHROMIUM_BROWSER_VERSION_PATTERN.matcher(this.userAgentStr);
      int version = -1;
      if (matcher.find()) {
         version = this.getInt(matcher.group(1));
      }

      return version >= major;
   }

   public int getInt(String str) {
      if (str != null) {
         try {
            return Integer.parseInt(str);
         } catch (NumberFormatException var3) {
            LOGGER.log(Level.FINE, "HTTPCookie Class Number Format Exception", (Throwable)var3);
         }
      }

      return -1;
   }

   static {
      String confDirPath = SecurityUtil.getSecurityConfigurationDir();
      String userAgentRegexFilePath = confDirPath + File.separator + "regexes.yaml";

      try {
         userAgentParser = new Parser(new FileInputStream(userAgentRegexFilePath));
         LOGGER.log(Level.INFO, " regexes.yaml is being loaded from {0}", userAgentRegexFilePath);
      } catch (FileNotFoundException var3) {
         throw new RuntimeException("File \"regexes.yaml\" doesnot exist at " + confDirPath + " it must be fetched from the security conf location ");
      }

      Pattern pattern = Pattern.compile(
         ".*(iphone|ipod|android|mobile|blackberry|opera mini|opera mobi|skyfire|maemo|windows phone|palm|iemobile|symbian|symbianos|fennec|mobile|sonyericsson|micromax|motorola|nokia|samsung|karbonn|htc|spice|lg-lg225|lg-a130|lg-cb630|alcatel|mtc540|acer_e101|amoi|ot-s686|ot-s692|asus-j206|asus-j501|asus-m303|asus-v80|asus-z801|cdm-8910|gt-i8350|gt-i8700|gt-i8710|gt-i8750|gt-i9300|gt-i9505|gt-s7530|le070|omnia 7|benq|(?:m|b|id)[ _]?bot[ _]?[0-9]+|power bot|generic smartphone|generic feature phone).*"
      );
      DEVICEPATTERNS.put(UserAgent.DeviceType.MOBILE.value, pattern);
      pattern = Pattern.compile(
         ".*(ipad|iprod|android 3|sch-i800|tablet|playbook|tablet|kindle|gt-p1000|sgh-t849|sgh-i987|shw-m180s|shw-m180l|sph-p100|a511|dell streak|silk|a101it|a70bht|nook|mid7015|ideos s7|sc-01c|m[ _]bot[ _]tab).*"
      );
      DEVICEPATTERNS.put(UserAgent.DeviceType.TABLET.value, pattern);
      pattern = Pattern.compile(".*(googletv|smarttv|nettv|hbbtv|TV|playstation|nitendo|kylo|libnup|lg|sansui).*");
      DEVICEPATTERNS.put(UserAgent.DeviceType.TV.value, pattern);
      pattern = Pattern.compile(".*(desktop|mac).*");
      DEVICEPATTERNS.put(UserAgent.DeviceType.DESKTOP.value, pattern);
      pattern = Pattern.compile(".*(bot|spider).*");
      DEVICEPATTERNS.put(UserAgent.DeviceType.BOT.value, pattern);
   }

   public static enum DeviceType {
      MOBILE("MOBILE"),
      TABLET("TABLET"),
      TV("TV"),
      DESKTOP("DESKTOP"),
      BOT("BOT");

      private final String value;

      private DeviceType(String value) {
         this.value = value;
      }

      public String getValue() {
         return this.value;
      }
   }
}
