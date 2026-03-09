package com.adventnet.iam.xss;

import com.adventnet.iam.security.IAMSecurityException;
import com.adventnet.iam.security.SecurityFilter;
import com.adventnet.iam.security.SecurityRequestWrapper;
import com.adventnet.iam.security.SecurityUtil;
import com.zoho.waf.util.StringUtil;
import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class XSSFilterConfiguration {
   public static final Logger LOGGER = Logger.getLogger(XSSFilterConfiguration.class.getName());
   public static final int MATCH_INDEX_OF = 1;
   public static final int MATCH_STARTS_WITH = 2;
   public static final int MATCH_PATTERN = 3;
   public static final int REMOVE_NONE = 0;
   public static final int REMOVE_ELEMENT = 1;
   public static final int REMOVE_ATTRIBUTE = 2;
   List<String> removeElementNames = null;
   Pattern removeElementValuePattern = null;
   List<String> removeAttributeNames = null;
   List<XSSFilterConfiguration.AttributeValue> removeAttributeValues = null;
   HashMap<String, List<XSSFilterConfiguration.AttributeValue>> removeElementWithAttributes = null;
   Map<String, Pattern> allowedElemAttributeToValueMap = null;
   HashMap<String, XSSFilterConfiguration.AttributeValue> insertElementAttrs = null;
   Pattern trustedScriptDomainsPattern = null;
   Pattern whitelistedScriptDomainsPattern = null;
   boolean balanceHtmlTags = false;
   boolean xssDetectThrowError = false;
   boolean xssDetectSpaceEntityReference = true;
   protected boolean encodeElementValuesMarkupEntities = false;
   boolean ignoreMetaCharset = false;
   boolean removeComments = false;
   boolean removeCData = false;
   public XSSFilterConfiguration.ParserType parserType = XSSFilterConfiguration.ParserType.NEKO;
   private boolean allowDoctype = false;

   public XSSFilter createXSSFilter() {
      switch (this.parserType) {
         case JTIDY:
            return new JTidyXSSFilter();
         case ANTISAMY:
         case ANTISAMY_CSS:
         case ANTISAMY_CSSPROPERTIES:
            return new AntiSamyFilter();
         case NEKO:
         default:
            return new NekoXSSFilter();
      }
   }

   public XSSFilterConfiguration(Properties props) {
      LOGGER.log(Level.FINE, "Initialising properties started...");
      if (props.containsKey("allow-doctype")) {
         this.allowDoctype = "true".equals(props.getProperty("allow-doctype"));
      }

      if (props.containsKey("balance-html-tags")) {
         this.balanceHtmlTags = "true".equals(props.getProperty("balance-html-tags"));
      }

      if (props.containsKey("xss-filter-type")) {
         this.parserType = XSSFilterConfiguration.ParserType.valueOf(StringUtil.toUpperCase(props.getProperty("xss-filter-type")));
      }

      if (props.containsKey("xss-detect-throwerror")) {
         this.xssDetectThrowError = "true".equals(props.getProperty("xss-detect-throwerror"));
      }

      if (props.containsKey("xss-detect-space-entity-reference")) {
         this.xssDetectSpaceEntityReference = "true".equals(props.getProperty("xss-detect-space-entity-reference"));
      }

      if (props.containsKey("encode-element-values-markup-entities")) {
         this.encodeElementValuesMarkupEntities = "true".equals(props.getProperty("encode-element-values-markup-entities"));
      }

      this.removeElementNames = getTrimmedStringList(props.getProperty("remove-element-names"), ",");
      String removeElementValues = props.getProperty("remove-element-values");
      this.removeElementValuePattern = removeElementValues == null ? this.removeElementValuePattern : Pattern.compile(removeElementValues.trim());
      this.removeAttributeNames = getTrimmedStringList(props.getProperty("remove-attribute-names"), ",");
      String remattrvalues = props.getProperty("remove-attribute-values");
      if (remattrvalues != null) {
         String[] remAttrValues = getTrimmedStringArray(remattrvalues, ",");

         for (String remAttrVal : remAttrValues) {
            int type = 2;
            String str = remAttrVal;
            if (remAttrVal.indexOf("|") != -1) {
               String[] splittedStr = getTrimmedStringArray(remAttrVal, "[|]");
               str = splittedStr[0];
               if (splittedStr.length == 2 && "indexof".equalsIgnoreCase(splittedStr[1])) {
                  type = 1;
               } else if (splittedStr.length == 2 && "pattern".equalsIgnoreCase(splittedStr[1])) {
                  type = 3;
               }
            }

            XSSFilterConfiguration.AttributeValue attrValue = new XSSFilterConfiguration.AttributeValue(null, str, type);
            this.removeAttributeValues = (List<XSSFilterConfiguration.AttributeValue>)(this.removeAttributeValues == null
               ? new ArrayList<>()
               : this.removeAttributeValues);
            this.removeAttributeValues.add(attrValue);
         }
      }

      String allowelmtattr = props.getProperty("allow-element-attributes");
      if (allowelmtattr != null) {
         String[] allowElmtWitAttrs = getTrimmedStringArray(allowelmtattr, ",", false);

         for (String allowElmtWitAttr : allowElmtWitAttrs) {
            LOGGER.log(Level.FINE, "allowElmtWitAttr - {0} ", allowElmtWitAttr);
            if (allowElmtWitAttr.indexOf("|") != -1) {
               String[] splittedStr = getTrimmedStringArray(allowElmtWitAttr, "[|]", false);
               if (splittedStr.length == 3) {
                  String element = StringUtil.toLowerCase(splittedStr[0]);
                  String attribute = StringUtil.toLowerCase(splittedStr[1]);
                  String attrvalue = splittedStr[2];
                  if (this.allowedElemAttributeToValueMap == null) {
                     this.allowedElemAttributeToValueMap = new HashMap<>();
                  }

                  SecurityRequestWrapper securityRequest = (SecurityRequestWrapper)SecurityUtil.getCurrentRequest();
                  if (securityRequest != null) {
                     Pattern allwPat = SecurityFilter.getRegexPattern(securityRequest, attrvalue);
                     if (allwPat == null) {
                        LOGGER.log(Level.WARNING, "Undefined Allowed Element Attribute Pattern : {0}", attrvalue);
                        throw new IAMSecurityException("PATTERN_NOT_DEFINED");
                     }

                     this.allowedElemAttributeToValueMap.put(element + "|" + attribute, allwPat);
                     LOGGER.log(Level.FINE, "Added pattern To allowedElemAttributeToValueMap  - {0} ", this.allowedElemAttributeToValueMap);
                  }
               } else {
                  LOGGER.warning("Invalid allow-element-attribute values. Must be of format \"elementName|attributeName|attributeValuePatternName\"");
               }
            }
         }
      }

      String remelmtattr = props.getProperty("remove-element-attributes");
      if (remelmtattr != null) {
         String[] remElmtWitAttrs = getTrimmedStringArray(remelmtattr, ",");

         for (String remElmtWitAttr : remElmtWitAttrs) {
            LOGGER.log(Level.FINE, "remElmtWitAttr - {0} ", remElmtWitAttr);
            if (remElmtWitAttr.indexOf("|") != -1) {
               String[] splittedStr = getTrimmedStringArray(remElmtWitAttr, "[|]");
               if (splittedStr.length > 1 && !remElmtWitAttr.contains("[")) {
                  String elementx = splittedStr[0];
                  String attributex = splittedStr[1];
                  String attrvaluex = null;
                  int type = 2;
                  if (splittedStr.length == 4 && "pattern".equalsIgnoreCase(splittedStr[3])) {
                     attrvaluex = splittedStr[2];
                     type = 3;
                  } else if (splittedStr.length == 4 && "indexof".equalsIgnoreCase(splittedStr[3])) {
                     attrvaluex = splittedStr[2];
                     type = 1;
                  } else if (splittedStr.length >= 3) {
                     attrvaluex = splittedStr[2];
                  }

                  XSSFilterConfiguration.AttributeValue attrval = new XSSFilterConfiguration.AttributeValue(attributex, attrvaluex, type);
                  this.removeElementWithAttributes = this.removeElementWithAttributes == null ? new HashMap<>() : this.removeElementWithAttributes;
                  List<XSSFilterConfiguration.AttributeValue> attrvalueList = this.removeElementWithAttributes.get(elementx);
                  attrvalueList = (List<XSSFilterConfiguration.AttributeValue>)(attrvalueList == null ? new ArrayList<>() : attrvalueList);
                  attrvalueList.add(attrval);
                  this.removeElementWithAttributes.put(elementx, attrvalueList);
               } else if (splittedStr.length == 2) {
                  String attrStr = remElmtWitAttr.substring(remElmtWitAttr.indexOf("[") + 1, remElmtWitAttr.indexOf("]"));
                  String[] attrArray = getTrimmedStringArray(attrStr, "/");
                  String elementx = splittedStr[0];
                  int type = 2;

                  for (String attributex : attrArray) {
                     XSSFilterConfiguration.AttributeValue attrval = new XSSFilterConfiguration.AttributeValue(attributex, null, type);
                     this.removeElementWithAttributes = this.removeElementWithAttributes == null ? new HashMap<>() : this.removeElementWithAttributes;
                     List<XSSFilterConfiguration.AttributeValue> attrvalueList = this.removeElementWithAttributes.get(elementx);
                     attrvalueList = (List<XSSFilterConfiguration.AttributeValue>)(attrvalueList == null ? new ArrayList<>() : attrvalueList);
                     attrvalueList.add(attrval);
                     this.removeElementWithAttributes.put(elementx, attrvalueList);
                  }
               }
            }
         }
      }

      String inselmtattr = props.getProperty("insert-element-attributes");
      if (inselmtattr != null) {
         String[] insElmtAttrs = getTrimmedStringArray(inselmtattr, ",");

         for (String insElmtAttr : insElmtAttrs) {
            if (insElmtAttr.indexOf("|") != -1) {
               String[] splittedStr = getTrimmedStringArray(insElmtAttr, "[|]");
               if (splittedStr.length == 3) {
                  XSSFilterConfiguration.AttributeValue attrval = new XSSFilterConfiguration.AttributeValue(splittedStr[1], splittedStr[2], 2);
                  this.insertElementAttrs = this.insertElementAttrs == null ? new HashMap<>() : this.insertElementAttrs;
                  this.insertElementAttrs.put(splittedStr[0], attrval);
               }
            }
         }
      }

      String trustedScriptDomains = props.getProperty("trusted-script-domains");
      this.trustedScriptDomainsPattern = trustedScriptDomains == null
         ? this.trustedScriptDomainsPattern
         : Pattern.compile(StringUtil.toLowerCase(trustedScriptDomains));
      String whitelistedScriptDomains = props.getProperty("whitelisted-script-domains");
      this.whitelistedScriptDomainsPattern = whitelistedScriptDomains == null
         ? this.whitelistedScriptDomainsPattern
         : Pattern.compile(StringUtil.toLowerCase(whitelistedScriptDomains));
      if (props.containsKey("ignore-meta-charset")) {
         this.ignoreMetaCharset = "true".equals(props.getProperty("ignore-meta-charset"));
      }

      if (props.containsKey("remove-comments")) {
         this.removeComments = "true".equals(props.getProperty("remove-comments"));
      }

      if (props.containsKey("remove-cdata")) {
         this.removeCData = "true".equals(props.getProperty("remove-cdata"));
      }

      LOGGER.log(Level.FINE, "Initialising properties ended...");
   }

   public int removeXSSElementOrAttribute(String elemNameStr, String attrNameStr, String attrValueStr) {
      if (this.allowedElemAttributeToValueMap != null && this.allowedElemAttributeToValueMap.containsKey(elemNameStr + "|" + attrNameStr)) {
         Pattern allowedPattern = this.allowedElemAttributeToValueMap.get(elemNameStr + "|" + attrNameStr);
         if (allowedPattern.matcher(attrValueStr).matches()) {
            LOGGER.log(Level.FINE, "value : {0}  matches AllowedURLPattern : {1}", new Object[]{attrValueStr, allowedPattern});
            return 0;
         } else {
            LOGGER.log(Level.FINE, "value : {0}  Does not matches AllowedURLPattern : {1}", new Object[]{attrValueStr, allowedPattern});
            return 1;
         }
      } else {
         if (this.removeElementWithAttributes != null && this.removeElementWithAttributes.get(elemNameStr) != null) {
            for (XSSFilterConfiguration.AttributeValue attrvalue : this.removeElementWithAttributes.get(elemNameStr)) {
               if (attrvalue != null) {
                  String remAttrVal = attrvalue.value;
                  if (attrNameStr.startsWith(attrvalue.name)
                     && (remAttrVal == null || this.isXSSAttributeValue(attrValueStr, remAttrVal, attrvalue.valueMatchType))) {
                     return 2;
                  }
               }
            }
         }

         if (this.removeAttributeNames != null) {
            for (String remAttrName : this.removeAttributeNames) {
               if (StringUtil.toLowerCase(attrNameStr).startsWith(remAttrName)) {
                  return 2;
               }
            }
         }

         if (this.removeAttributeValues != null) {
            for (XSSFilterConfiguration.AttributeValue attrvaluex : this.removeAttributeValues) {
               if (attrvaluex != null) {
                  String remAttrVal = attrvaluex.value;
                  if (remAttrVal != null && this.isXSSAttributeValue(attrValueStr, remAttrVal, attrvaluex.valueMatchType)) {
                     return 2;
                  }
               }
            }
         }

         return 0;
      }
   }

   public static String removeUnwanted(String value) {
      try {
         String tmpvalue = URLDecoder.decode(value, "UTF-8");
         tmpvalue = XSSUtil.removeComment(tmpvalue);
         return tmpvalue.replaceAll("\\s|\\/0", "");
      } catch (Exception var2) {
         LOGGER.log(Level.FINE, var2.getMessage(), (Throwable)var2);
         return value;
      }
   }

   boolean isXSSAttributeValue(String attrValue, String xssAttrValue, int type) {
      String tmpValue = removeUnwanted(attrValue);
      if (this.xssDetectSpaceEntityReference) {
         tmpValue = tmpValue.replaceAll("(&tab;|&newline;)", "");
         tmpValue = tmpValue.trim();
      }

      if (type == 3) {
         SecurityRequestWrapper securityRequest = (SecurityRequestWrapper)SecurityUtil.getCurrentRequest();
         if (securityRequest != null) {
            Pattern removePattern = SecurityFilter.getRegexPattern(securityRequest, xssAttrValue);
            if (removePattern != null) {
               if (removePattern.matcher(attrValue).find()) {
                  return true;
               }

               if (removePattern.matcher(tmpValue).find()) {
                  return true;
               }
            }
         }
      } else if (type == 2) {
         if (attrValue.startsWith(xssAttrValue) || XSSUtil.TRIM_CTRLCHARS_PATTERN.matcher(attrValue).replaceAll("").startsWith(xssAttrValue)) {
            return true;
         }

         if (tmpValue.startsWith(xssAttrValue) || XSSUtil.TRIM_CTRLCHARS_PATTERN.matcher(tmpValue).replaceAll("").startsWith(xssAttrValue)) {
            return true;
         }
      } else if (type == 1) {
         if (attrValue.indexOf(xssAttrValue) != -1 || XSSUtil.TRIM_CTRLCHARS_PATTERN.matcher(attrValue).replaceAll("").indexOf(xssAttrValue) != -1) {
            return true;
         }

         if (tmpValue.indexOf(xssAttrValue) != -1 || XSSUtil.TRIM_CTRLCHARS_PATTERN.matcher(tmpValue).replaceAll("").indexOf(xssAttrValue) != -1) {
            return true;
         }
      }

      return false;
   }

   public XSSFilterConfiguration.AttributeValue getInsertAttribute(String elmt) {
      return this.insertElementAttrs != null && this.insertElementAttrs.containsKey(elmt) ? this.insertElementAttrs.get(elmt) : null;
   }

   public boolean isRemoveElement(String elmt) {
      return this.removeElementNames != null && this.removeElementNames.contains(elmt);
   }

   public boolean getRemoveElementValue(String value) {
      if (this.removeElementValuePattern != null) {
         Matcher mat = this.removeElementValuePattern.matcher(value);
         if (mat.find()) {
            return true;
         }
      }

      return false;
   }

   protected String encodeElementValuesMarkupEntities(String elemValue, boolean isStyle) {
      if (!isStyle) {
         elemValue = elemValue.replaceAll(">", "&gt;");
      }

      return elemValue.replaceAll("<", "&lt;");
   }

   public boolean isAllowedScript(String domain, String srcValue) {
      if (this.isWhitelistedDomain(domain)) {
         return true;
      } else {
         if (srcValue != null) {
            String srcDomain = SecurityUtil.getDomain(srcValue);
            if (this.trustedScriptDomainsPattern.matcher(srcDomain).matches() || this.whitelistedScriptDomainsPattern.matcher(srcDomain).matches()) {
               return true;
            }
         }

         return false;
      }
   }

   public boolean isWhitelistedDomain(String domain) {
      return domain != null && this.whitelistedScriptDomainsPattern.matcher(SecurityUtil.getDomain(domain)).matches();
   }

   public boolean isIgnoredMetaCharset() {
      return this.ignoreMetaCharset;
   }

   public boolean isRemoveComments() {
      return this.removeComments;
   }

   public boolean isRemoveCData() {
      return this.removeCData;
   }

   public boolean isAllowDoctype() {
      return this.allowDoctype;
   }

   @Override
   public String toString() {
      String retStr = "removeElementNames - " + this.removeElementNames.toString();
      retStr = retStr
         + "\n removeElementValuePattern - "
         + (this.removeElementValuePattern == null ? this.removeElementValuePattern : this.removeElementValuePattern.toString());
      retStr = retStr + "\n removeAttributeNames - " + (this.removeAttributeNames == null ? this.removeAttributeNames : this.removeAttributeNames.toString());
      retStr = retStr
         + "\n removeAttributeValues - "
         + (this.removeAttributeValues == null ? this.removeAttributeValues : this.removeAttributeValues.toString());
      retStr = retStr
         + "\n removeElementWithAttributes - "
         + (this.removeElementWithAttributes == null ? this.removeElementWithAttributes : this.removeElementWithAttributes.toString());
      retStr = retStr + "\n insertElementAttrs - " + (this.insertElementAttrs == null ? this.insertElementAttrs : this.insertElementAttrs.toString());
      retStr = retStr + "\n allowElementAttributes - " + this.allowedElemAttributeToValueMap;
      retStr = retStr
         + "\n trustedScriptDomainsPattern - "
         + (this.trustedScriptDomainsPattern == null ? this.trustedScriptDomainsPattern : this.trustedScriptDomainsPattern.toString());
      return retStr
         + "\n whitelistedScriptDomainsPattern - "
         + (this.whitelistedScriptDomainsPattern == null ? this.whitelistedScriptDomainsPattern : this.whitelistedScriptDomainsPattern.toString());
   }

   public static String[] getTrimmedStringArray(String valStr, String delim) {
      return getTrimmedStringArray(valStr, delim, true);
   }

   public static String[] getTrimmedStringArray(String valStr, String delim, boolean toLowerCase) {
      if (valStr == null) {
         return null;
      } else {
         String[] vals = null;
         if (toLowerCase) {
            vals = StringUtil.toLowerCase(valStr).split(delim);
         } else {
            vals = valStr.split(delim);
         }

         for (int i = 0; i < vals.length; i++) {
            vals[i] = vals[i].trim();
         }

         return vals;
      }
   }

   public static List<String> getTrimmedStringList(String valStr, String delim) {
      if (valStr == null) {
         return null;
      } else {
         String[] vals = StringUtil.toLowerCase(valStr).split(delim);
         List<String> valList = new ArrayList<>();

         for (int i = 0; i < vals.length; i++) {
            valList.add(vals[i].trim());
         }

         return valList;
      }
   }

   public class AttributeValue {
      public String name;
      public String value;
      public int valueMatchType = 2;

      AttributeValue(String name, String value, int type) {
         this.name = name;
         this.value = value;
         this.valueMatchType = type;
      }

      @Override
      public String toString() {
         return " name : " + this.name + ", value : " + this.value + ", valueMatchType : " + this.valueMatchType + ";";
      }
   }

   public static enum ParserType {
      JTIDY,
      NEKO,
      ANTISAMY,
      ANTISAMY_CSS,
      ANTISAMY_CSSPROPERTIES;
   }
}
