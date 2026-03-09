package com.adventnet.iam.xss;

import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.iam.security.SecurityUtil;
import com.zoho.waf.util.StringUtil;
import java.io.File;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Validator;
import org.htmlunit.cyberneko.HTMLScanner;
import org.owasp.validator.html.Policy;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

public class XSSUtil {
   public static Pattern XSSPATTERN = null;
   public static Pattern TRIM_CTRLCHARS_PATTERN = Pattern.compile("[\\x00]");
   public static Pattern ENCODE_CHECK_PATTERN = Pattern.compile("(?:(%3(c|C)))");
   private static boolean enableTrustedDomainScriptTags = false;
   static final Logger logger = Logger.getLogger(XSSUtil.class.getName());
   Properties xssElementRemoverProps = null;
   Properties cssFilterProps = null;
   boolean filterCSSOnly = false;
   boolean filterCSSRawDeclarations = false;
   boolean enableCanonicalizeStrict = false;
   boolean balanceHtmlTags = false;
   boolean htmlDontDecode = false;
   boolean enableCanonicalization = true;
   private AntiSamyFilter antiSamyFilter;
   private static int maxLogSize = -1;
   public static InheritableThreadLocal<HashMap<String, XSSUtil.XSSParserVars>> currentXSSVars = new InheritableThreadLocal<>();
   String name = null;
   boolean extendsFilterInit = false;
   String extendsFilter = null;
   private static Pattern commentPattern = Pattern.compile("((<!--((?!-->).)*-->)|(/\\*((?!\\*/).)*\\*/))", 32);
   boolean antisamySchemaErrorOccurred = false;

   public List<String> getRemovedElements() {
      XSSUtil.XSSParserVars xssParserVars = this.getCurrentXSSUtilVars();
      return xssParserVars != null && xssParserVars.xssFilter != null ? xssParserVars.xssFilter.getRemovedElements() : null;
   }

   XSSUtil.XSSParserVars getCurrentXSSUtilVars() {
      HashMap<String, XSSUtil.XSSParserVars> xssVarMap = currentXSSVars.get();
      return xssVarMap != null ? xssVarMap.get(this.name) : null;
   }

   public String getName() {
      return this.name;
   }

   public Properties getInitProperties() {
      return this.xssElementRemoverProps != null ? this.xssElementRemoverProps : this.cssFilterProps;
   }

   public boolean balanceHtmlTags() {
      return this.balanceHtmlTags;
   }

   public boolean isFilterExtended() {
      return this.extendsFilterInit;
   }

   public String getExtendsFilter() {
      return this.extendsFilter;
   }

   public void extendFilterProps(XSSUtil extendsXssUtil) {
      if (extendsXssUtil.getExtendsFilter() != null) {
         logger.severe("XSSUtil : " + this.name + " cannot extend already extended XSSUtil : " + extendsXssUtil.getExtendsFilter());
      } else {
         if (!this.extendsFilterInit) {
            Properties extendsXSSProps = new Properties();
            extendsXSSProps.putAll(extendsXssUtil.getInitProperties());
            logger.log(Level.FINE, "Name {0}  PROPS : {1} EXTEND-PROPS : {2}", new Object[]{this.name, this.getInitProperties(), extendsXSSProps});
            extendsXSSProps.putAll(this.getInitProperties());
            this.init(extendsXSSProps);
            logger.log(Level.FINE, "XSSUtil {0} EXTENDED PROPS : {1} ", new Object[]{this.name, this.getInitProperties()});
            this.extendsFilterInit = true;
         }
      }
   }

   public XSSUtil(Properties props) {
      this.init(props);
   }

   public static void initXSSDetectPattern(String xssDetectPattern, String xssDetectPatternExt, String encodingCheckPattern, String trimCtrlCharPattern) throws Exception {
      if (xssDetectPattern != null && xssDetectPattern.length() > 0) {
         if (xssDetectPatternExt != null && xssDetectPatternExt.length() > 0) {
            XSSPATTERN = Pattern.compile("(?:" + xssDetectPattern + "|" + xssDetectPatternExt + ")");
         } else {
            XSSPATTERN = Pattern.compile(xssDetectPattern);
         }

         logger.log(Level.FINE, "Compiled XSS Pattern : {0}", XSSPATTERN.toString());
         if (encodingCheckPattern != null && encodingCheckPattern.length() > 0) {
            ENCODE_CHECK_PATTERN = Pattern.compile(encodingCheckPattern);
            logger.log(Level.FINE, "Compiled ENCODING CHECK Pattern : {0}", ENCODE_CHECK_PATTERN.toString());
         }

         if (trimCtrlCharPattern != null && trimCtrlCharPattern.length() > 0) {
            TRIM_CTRLCHARS_PATTERN = Pattern.compile(trimCtrlCharPattern);
            logger.log(Level.FINE, "Compiled TRIM_CTRLCHARS_PATTERN Pattern : {0}", TRIM_CTRLCHARS_PATTERN.toString());
         }
      } else {
         throw new RuntimeException("Invalid xss.detect.pattern in SecurityFilter properties");
      }
   }

   public static void enableTrustedDomainScriptTags() {
      enableTrustedDomainScriptTags = true;
   }

   public static boolean isEnableTrustedDomainScriptTags() {
      return enableTrustedDomainScriptTags;
   }

   void init(Properties props) {
      if (props != null && !props.isEmpty()) {
         this.name = props.getProperty("name");
         if ("true".equals(props.getProperty("enable-canonicalize-strict"))) {
            this.enableCanonicalizeStrict = true;
         }

         if ("true".equals(props.getProperty("filter-css-only"))) {
            this.filterCSSOnly = true;
            this.filterCSSRawDeclarations = "true".equals(props.getProperty("filter-css-raw-declarations"));
            this.cssFilterProps = props;
         } else {
            this.xssElementRemoverProps = props;
            this.balanceHtmlTags = "true".equals(props.getProperty("balance-html-tags"));
            this.htmlDontDecode = "true".equals(props.getProperty("html-dont-decode"));
            if (props.containsKey("enable-canonicalization")) {
               this.enableCanonicalization = "true".equals(props.getProperty("enable-canonicalization"));
            }

            this.extendsFilter = props.getProperty("extends");
         }

         this.validateAntisamyPolicyAgainstSchema(props);
      } else {
         logger.log(Level.WARNING, "XSS Configurations null. Not initialized");
      }
   }

   public static boolean detectXSS(String value) {
      return detectXSS(value, false);
   }

   public static boolean detectXSS(String value, boolean enableXSSTimeoutMatcher) {
      if (value == null) {
         return false;
      } else if (detect(value, enableXSSTimeoutMatcher)) {
         return true;
      } else {
         if (ENCODE_CHECK_PATTERN.matcher(value).find()) {
            logger.log(Level.FINE, "Encoding detected. Canonicalize the string");
            String tmpValue = IAMEncoder.encoder().canonicalize(value);
            if (tmpValue == null || tmpValue != null && detect(tmpValue, enableXSSTimeoutMatcher)) {
               return true;
            }
         }

         if (value.contains(";base64,")) {
            String tmpValue = value.substring(value.indexOf(";base64,") + ";base64".length(), value.length());

            try {
               tmpValue = new String(SecurityUtil.BASE64_DECODE(tmpValue));
               if (detect(tmpValue, enableXSSTimeoutMatcher)) {
                  logger.log(Level.WARNING, "XSSUtil-Base64Decoder Hack{0}", getLogString(tmpValue));
                  return true;
               }
            } catch (Exception var4) {
               logger.log(Level.WARNING, "XSSUtil-Base64Decoder {0}", var4.getMessage());
            }
         }

         return false;
      }
   }

   public String filterXSS(String value) {
      return this.filterXSS(null, value);
   }

   public String filterXSS(String domain, String value) {
      return this.filterXSS(domain, value, "UTF-8");
   }

   public String filterXSS(String domain, String strValue, String encoding) {
      if (this.extendsFilter != null && !this.extendsFilterInit) {
         throw new IAMSecurityException("XSS extends filter not loaded : " + this.extendsFilter);
      } else if (strValue == null) {
         return strValue;
      } else {
         String value = strValue;
         if (this.enableCanonicalization && ENCODE_CHECK_PATTERN.matcher(strValue).find()) {
            value = IAMEncoder.encoder().canonicalize(strValue);
            if (value == null && this.enableCanonicalizeStrict) {
               logger.log(Level.SEVERE, "After Canonicalize value is {0}", getLogString(value));
               throw new IAMSecurityException("CANONICALIZE_FAILED");
            }
         }

         if (value == null) {
            logger.log(Level.SEVERE, "Canonicalize failed . Filtering orig STR for NOW {0}", getLogString(strValue));
            String result = this.filter(domain, strValue, encoding);
            return !this.checkAlteredStatus() ? strValue : result;
         } else {
            String result = this.filter(domain, value, encoding);
            if (!this.checkXSSAlteredStatus() && (this.htmlDontDecode || !this.balanceHtmlTags)) {
               return this.htmlDontDecode && this.balanceHtmlTags ? this.balanceHTMLContent(strValue) : strValue;
            } else {
               return result;
            }
         }
      }
   }

   boolean checkAlteredStatus() {
      return this.balanceHtmlTags ? true : this.checkXSSAlteredStatus();
   }

   boolean checkXSSAlteredStatus() {
      XSSUtil.XSSParserVars xssParserVars = this.getCurrentXSSUtilVars();
      if (xssParserVars == null) {
         return false;
      } else {
         CSSUtil cssUtil = xssParserVars.cssUtil;
         XSSFilter xssFilter = xssParserVars.xssFilter;
         if (xssFilter != null && xssFilter.isAltered()) {
            logger.fine("xssFilter.altered " + xssFilter.isAltered());
            return true;
         } else if (xssFilter != null && xssFilter.isCSSUtilAltered()) {
            logger.fine("xssFilter.cssUtil.altered " + xssFilter.isCSSUtilAltered());
            return true;
         } else if (cssUtil != null && cssUtil.altered) {
            logger.fine("cssUtil.altered " + cssUtil.altered);
            return true;
         } else {
            return false;
         }
      }
   }

   public static boolean detect(String value, boolean enableTimeoutMatcher) {
      value = StringUtil.toLowerCase(value);
      if (value != null) {
         if (!enableTimeoutMatcher) {
            if (XSSPATTERN.matcher(value).find()) {
               return true;
            }

            if (TRIM_CTRLCHARS_PATTERN.matcher(value).find()) {
               value = TRIM_CTRLCHARS_PATTERN.matcher(value).replaceAll("");
               if (value != null && XSSPATTERN.matcher(value).find()) {
                  return true;
               }
            }
         } else {
            logger.log(Level.FINE, "Using  timeout matcher utility - MatcherUtil for XSS Detection Value : " + getLogString(value));

            try {
               if (SecurityUtil.getMatcherUtil().find(XSSPATTERN, value)) {
                  return true;
               }

               if (TRIM_CTRLCHARS_PATTERN.matcher(value).find()) {
                  value = TRIM_CTRLCHARS_PATTERN.matcher(value).replaceAll("");
                  if (value != null && SecurityUtil.getMatcherUtil().find(XSSPATTERN, value)) {
                     return true;
                  }
               }
            } catch (Exception var3) {
               logger.log(Level.SEVERE, "Exception occurred while validating the input against the XSS pattern.");
               logger.log(Level.FINE, "", (Throwable)var3);
               return true;
            }
         }
      }

      return false;
   }

   XSSUtil.XSSParserVars initializeXSSParserVars() {
      XSSUtil.XSSParserVars curXssVars = this.getCurrentXSSUtilVars();
      XSSFilter xssFilter = null;
      CSSUtil cssUtil = null;
      if (curXssVars != null) {
         xssFilter = curXssVars.xssFilter;
         cssUtil = curXssVars.cssUtil;
      }

      if (this.filterCSSOnly) {
         if (this.cssFilterProps != null) {
            if (cssUtil == null) {
               cssUtil = new CSSUtil(this.cssFilterProps);
            }

            cssUtil.altered = false;
         }
      } else if (xssFilter == null) {
         if (this.antiSamyFilter != null) {
            xssFilter = this.antiSamyFilter;
         } else {
            XSSFilterConfiguration xssFilterConfig = new XSSFilterConfiguration(this.xssElementRemoverProps);
            xssFilter = xssFilterConfig.createXSSFilter();
            xssFilter.init(this.xssElementRemoverProps, xssFilterConfig);
            if (xssFilterConfig.parserType == XSSFilterConfiguration.ParserType.ANTISAMY
               || xssFilterConfig.parserType == XSSFilterConfiguration.ParserType.ANTISAMY_CSS
               || xssFilterConfig.parserType == XSSFilterConfiguration.ParserType.ANTISAMY_CSSPROPERTIES) {
               this.antiSamyFilter = (AntiSamyFilter)xssFilter;
            }
         }
      } else {
         xssFilter.reset();
         if (xssFilter.cssUtil == null) {
            xssFilter.cssUtil = new CSSUtil(this.xssElementRemoverProps);
         }
      }

      if (curXssVars == null) {
         curXssVars = new XSSUtil.XSSParserVars(cssUtil, xssFilter);
         HashMap<String, XSSUtil.XSSParserVars> xssVarMap = currentXSSVars.get();
         if (xssVarMap == null) {
            xssVarMap = new HashMap<>();
            currentXSSVars.set(xssVarMap);
         }

         xssVarMap.put(this.name, curXssVars);
      }

      return curXssVars;
   }

   public String filter(String domain, String string, String encoding) {
      if (string == null) {
         return null;
      } else {
         try {
            string = string.replaceAll("\u0000", "");
            XSSUtil.XSSParserVars xssParserVars = this.initializeXSSParserVars();
            XSSFilter xssFilter = xssParserVars.xssFilter;
            CSSUtil cssUtil = xssParserVars.cssUtil;
            if (this.filterCSSOnly) {
               return this.filterCSSRawDeclarations ? cssUtil.cleanStyleDeclaration(string) : cssUtil.cleanStyleSheet(string);
            } else if (xssFilter == null) {
               logger.log(Level.SEVERE, "Skip cleanXSS as no remove element/attributes specified or Parser init failed");
               return string;
            } else {
               return xssFilter.filterXSS(domain, string, encoding);
            }
         } catch (Exception var8) {
            if (var8.getClass().getSimpleName().equals("IAMSecurityException")) {
               IAMSecurityException ise = (IAMSecurityException)var8;
               if (ise.getErrorCode().equals("XSS_DETECTED")
                  || ise.getErrorCode().equals("PATTERN_NOT_DEFINED")
                  || ise.getErrorCode().equals("INVALID_XSSFILTER_CONFIGURATION")
                  || ise.getErrorCode().equals("HTML_PARSE_FAILED")) {
                  throw ise;
               }
            }

            logger.log(Level.WARNING, "Error cleanXSSViaHTMLParser {0} Returning string for NOW \n{1}", new Object[]{var8.getMessage(), getLogString(string)});
            return string;
         }
      }
   }

   public String balanceHTMLContent(String content) {
      XSSUtil.XSSParserVars xssParserVars = this.initializeXSSParserVars();
      XSSFilter xssFilter = xssParserVars.xssFilter;
      return xssFilter.balanceHTMLContent(content, "UTF-8");
   }

   public static boolean isValid(Object value) {
      return value != null && !value.equals("") && !value.equals("null");
   }

   public static String removeComment(String value) {
      if (value == null) {
         return null;
      } else {
         value = value.trim();
         Matcher m = commentPattern.matcher(value);

         while (m.find()) {
            String temp = m.group();
            value = value.replace(temp, "");
         }

         return value;
      }
   }

   public void setMaxLogSize(int maxLogSize) {
      XSSUtil.maxLogSize = maxLogSize;
   }

   public static String getLogString(String origString) {
      String logString = origString;
      if (origString.length() > maxLogSize && maxLogSize != -1) {
         logString = origString.substring(0, maxLogSize);
         logString = logString + "...";
      }

      return logString;
   }

   public static boolean isValidHTMLDoctypeDeclaration(String rootElementName, String publicId, String systemId) {
      if ("html".equalsIgnoreCase(rootElementName)) {
         if (publicId == null && (systemId == null || "about:legacy-compat".equalsIgnoreCase(systemId))) {
            return true;
         }

         String publicIdLc;
         if (publicId != null
            && HTMLScanner.HTML_4_01_PUB_VS_SYS_ID_MAP.containsKey(publicIdLc = StringUtil.toLowerCase(publicId))
            && (systemId == null || ((String)HTMLScanner.HTML_4_01_PUB_VS_SYS_ID_MAP.get(publicIdLc)).equalsIgnoreCase(systemId))) {
            return true;
         }
      }

      return false;
   }

   private void validateAntisamyPolicyAgainstSchema(Properties properties) throws IAMSecurityException {
      if (properties.containsKey("xss-filter-type")) {
         XSSFilterConfiguration.ParserType parserType = XSSFilterConfiguration.ParserType.valueOf(
            StringUtil.toUpperCase(properties.getProperty("xss-filter-type"))
         );
         switch (parserType) {
            case ANTISAMY:
            case ANTISAMY_CSS:
            case ANTISAMY_CSSPROPERTIES:
               String antisamyPolicyFile = SecurityUtil.getSecurityConfigurationDir() + File.separator + properties.getProperty("whitelist-policy");
               InputStream antisamyXSDStream = Policy.class.getClassLoader().getResourceAsStream("antisamy.xsd");
               this.validateAntisamyPolicyAgainstSchema(new File(antisamyPolicyFile), antisamyXSDStream);
         }
      }
   }

   private void validateAntisamyPolicyAgainstSchema(File antisamyPolicyFile, InputStream antisamyXSDStream) {
      if (antisamyPolicyFile.exists() && antisamyXSDStream != null) {
         try {
            Validator validator = SecurityUtil.getXMLSchemaFactoryFromThreadLocal().newSchema(new StreamSource(antisamyXSDStream)).newValidator();
            validator.setErrorHandler(new ErrorHandler() {
               @Override
               public void warning(SAXParseException exception) throws SAXException {
                  XSSUtil.logger.log(Level.WARNING, exception.toString());
               }

               @Override
               public void fatalError(SAXParseException exception) throws SAXException {
                  XSSUtil.this.antisamySchemaErrorOccurred = true;
                  XSSUtil.logger.log(Level.SEVERE, exception.toString());
               }

               @Override
               public void error(SAXParseException exception) throws SAXException {
                  XSSUtil.this.antisamySchemaErrorOccurred = true;
                  XSSUtil.logger.log(Level.SEVERE, exception.toString());
               }
            });
            validator.validate(new StreamSource(antisamyPolicyFile));
         } catch (Exception var4) {
            logger.log(Level.SEVERE, "Antisamy XSD validation gets failed, Error Msg: {0}", new Object[]{var4});
            throw new IAMSecurityException("INVALID_XSSFILTER_CONFIGURATION");
         }

         if (this.antisamySchemaErrorOccurred) {
            logger.log(Level.SEVERE, "Antisamy XSD validation gets failed");
            throw new IAMSecurityException("INVALID_XSSFILTER_CONFIGURATION");
         }
      }
   }

   static class XSSParserVars {
      CSSUtil cssUtil = null;
      XSSFilter xssFilter = null;

      XSSParserVars(CSSUtil cssUtil, XSSFilter xssFilter) {
         this.cssUtil = cssUtil;
         this.xssFilter = xssFilter;
      }
   }
}
