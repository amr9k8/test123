package com.zoho.security.validator.zip;

import com.adventnet.iam.security.IAMSecurityException;
import com.zoho.waf.util.StringUtil;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.w3c.dom.Element;

public class ZipSanitizerRule {
   private String name = null;
   private String action = null;
   private long max_extraction_size = -1L;
   private int max_level = -1;
   private int max_files_count = -1;
   private List<String> allowedExtensions = null;
   private List<String> blockedExtensions = null;
   private Pattern allowedContentTypes = null;
   private Pattern blockedContentTypes = null;
   private boolean isSkipInvalidEntries = false;
   private static final Logger LOGGER = Logger.getLogger(ZipSanitizerRule.class.getName());

   public ZipSanitizerRule() {
      this.action = "error";
      this.max_extraction_size = 2147483648L;
      this.max_level = 10;
      this.max_files_count = 3000;
      this.blockedExtensions = this.getArrayList(
         "ade|adp|app|asa|asp|bas|bat|cer|chm|cmd|com|cpl|crt|csh|dll|exe|fxp|hlp|hta|htr|inf|ins|isp|its|js|jse|ksh|lnk|mad|maf|mag|mam|maq|mar|mas|mat|mau|mav|maw|mda|mdb|mde|mdt|mdw|mdz|mht|msc|msi|msp|mst|ocx|ops|pcd|pif|prf|prg|reg|scf|scr|sct|shb|shs|tmp|url|vb|vbe|vbs|vbx|vsmacros|vss|vst|vsw|ws|wsc|wsf|wsh|xsl|docm|dotm|xlsm|xltm|xlam|pptm|potm|ppam|ppsm|sldm",
         "\\|"
      );
      this.blockedContentTypes = this.getPattern(
         "(application/x-msdownload; format=.*)|application/x-bat|application/vnd.ms-htmlhelp|application/x-msdownload|application/x-matlab-data|application/x-msaccess|multipart/related|audio/adpcm|text/asp|text/x-basic|application/pkix-cert|application/x-x509-ca-cert|application/x-csh|application/x-dosexec|application/winhlp|application/javascript|application/vnd.ecowin.chart|application/x-ms-installer|application/x-ms-installer|application/x-ms-installer|application/pics-rules|text/x-vbdotnet|text/x-vbscript|application/vnd.visio|application/vnd.ms-word.document.macroenabled.12|application/vnd.ms-word.template.macroenabled.12|application/vnd.ms-excel.sheet.macroenabled.12|application/vnd.ms-excel.template.macroenabled.12|application/vnd.ms-excel.addin.macroenabled.12|application/vnd.ms-powerpoint.presentation.macroenabled.12|application/vnd.ms-powerpoint.template.macroenabled.12|application/vnd.ms-powerpoint.addin.macroenabled.12|application/vnd.ms-powerpoint.slideshow.macroenabled.12|application/vnd.ms-powerpoint.slide.macroenabled.12"
      );
   }

   public ZipSanitizerRule(
      String name,
      String action,
      long max_size_KB,
      int max_level,
      int max_files_count,
      List<String> allowedExtensions,
      List<String> blockedExtensions,
      Pattern allowedContentTypes,
      Pattern blockedContentTypes
   ) {
      this.setName(name);
      this.setAction(action);
      this.setMax_extraction_size(max_size_KB);
      this.setMax_level(max_level);
      this.setMax_files_count(max_files_count);
      this.setAllowedExtensions(allowedExtensions);
      this.setBlockedExtensions(blockedExtensions);
      this.setAllowedContentTypes(allowedContentTypes);
      this.setBlockedContentTypes(blockedContentTypes);
      this.validateConfiguration();
   }

   public ZipSanitizerRule(Element element) {
      this.name = element.getAttribute("name");
      String actionStr = StringUtil.toLowerCase(element.getAttribute("action"));
      this.action = isValid(actionStr) ? actionStr : "error";
      String max_size = element.getAttribute("max-extraction-size");
      this.max_extraction_size = isValid(max_size) ? Long.parseLong(max_size) * 1024L : 2147483648L;
      String max_l = element.getAttribute("max-level");
      this.max_level = isValid(max_l) ? Integer.parseInt(max_l) : 10;
      String max_fc = element.getAttribute("max-files-count");
      this.max_files_count = isValid(max_fc) ? Integer.parseInt(max_fc) : 3000;
      String allowedextns = element.getAttribute("allowed-extensions");
      this.allowedExtensions = isValid(allowedextns) ? this.getArrayList(StringUtil.toLowerCase(allowedextns), "\\|") : null;
      String blockedextns = element.getAttribute("blocked-extensions");
      this.blockedExtensions = isValid(blockedextns) ? this.getArrayList(StringUtil.toLowerCase(blockedextns), "\\|") : null;
      String allowedtypes = element.getAttribute("allowed-content-types");
      this.allowedContentTypes = isValid(allowedtypes) ? this.getPattern(allowedtypes) : null;
      String blockedtypes = element.getAttribute("blocked-content-types");
      this.blockedContentTypes = isValid(blockedtypes) ? this.getPattern(blockedtypes) : null;
      this.isSkipInvalidEntries = "true".equalsIgnoreCase(element.getAttribute("skip-invalid-entries"));
      if (this.isSkipInvalidEntries && !"error".equals(this.action)) {
         LOGGER.log(
            Level.SEVERE, "Incorrect configuration for action \"{0}\" , \"skip-invalid-entries\" is allowed only for \"error\" mode", new Object[]{this.action}
         );
         throw new IAMSecurityException("INVALID_CONFIGURATION");
      } else {
         this.validateConfiguration();
      }
   }

   private void validateConfiguration() {
      if (!isValid(this.action)) {
         throw new RuntimeException("\"action\" attribute is mandatory configuration for zip-extractor rule \"+name+\" ");
      } else if (this.allowedExtensions != null && this.blockedExtensions != null) {
         throw new RuntimeException("Both \"allowed-extensions\" and \"blocked-extensions\" attributes are not allowed for zip-extractor rule \"+name+\" ");
      } else if (this.allowedContentTypes != null && this.blockedContentTypes != null) {
         throw new RuntimeException(
            "Both \"allowed-content-types\" and \"blocked-content-types\" attributes are not allowed for zip-extractor rule \"+name+\" "
         );
      }
   }

   private Pattern getPattern(String contentTypes) {
      return Pattern.compile(contentTypes);
   }

   private List<String> getArrayList(String input, String splitByChar) {
      List<String> inputList = new ArrayList<>();
      String[] inputArray = input.split(splitByChar);

      for (int i = 0; i < inputArray.length; i++) {
         inputList.add(inputArray[i]);
      }

      return inputList;
   }

   public String getName() {
      return this.name;
   }

   public String getAction() {
      return this.action;
   }

   public boolean isSkipInvalidEntries() {
      return this.isSkipInvalidEntries;
   }

   public long getMax_extraction_size() {
      return this.max_extraction_size;
   }

   public int getMax_level() {
      return this.max_level;
   }

   public int getMax_files_count() {
      return this.max_files_count;
   }

   public List<String> getAllowedExtensions() {
      return this.allowedExtensions;
   }

   public List<String> getBlockedExtensions() {
      return this.blockedExtensions;
   }

   public Pattern getAllowedContentTypes() {
      return this.allowedContentTypes;
   }

   public Pattern getBlockedContentTypes() {
      return this.blockedContentTypes;
   }

   public static boolean isValid(Object value) {
      return value != null && !value.equals("null") && !value.equals("");
   }

   public void setName(String name) {
      this.name = name;
   }

   public void setAction(String action) {
      this.action = isValid(action) ? action : "error";
   }

   public void setMax_extraction_size(long max_size_KB) {
      this.max_extraction_size = max_size_KB != -1L ? max_size_KB * 1024L : 2147483648L;
   }

   public void setMax_level(int max_level) {
      this.max_level = max_level != -1 ? max_level : 10;
   }

   public void setMax_files_count(int max_files_count) {
      this.max_files_count = max_files_count != -1 ? max_files_count : 3000;
   }

   public void setAllowedExtensions(List<String> allowedExtensions) {
      this.allowedExtensions = allowedExtensions;
   }

   public void setBlockedExtensions(List<String> blockedExtensions) {
      this.blockedExtensions = blockedExtensions;
   }

   public void setAllowedContentTypes(Pattern allowedContentTypes) {
      this.allowedContentTypes = allowedContentTypes;
   }

   public void setBlockedContentTypes(Pattern blockedContentTypes) {
      this.blockedContentTypes = blockedContentTypes;
   }
}
