package com.adventnet.iam.xss;

import com.steadystate.css.parser.CSSOMParser;
import com.steadystate.css.parser.HandlerBase;
import com.steadystate.css.parser.SACParserCSS3;
import com.zoho.waf.util.StringUtil;
import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.io.StringReader;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.w3c.css.sac.CSSException;
import org.w3c.css.sac.CSSParseException;
import org.w3c.css.sac.InputSource;
import org.w3c.dom.css.CSSRule;
import org.w3c.dom.css.CSSRuleList;
import org.w3c.dom.css.CSSStyleDeclaration;
import org.w3c.dom.css.CSSStyleRule;
import org.w3c.dom.css.CSSStyleSheet;
import org.w3c.dom.css.CSSValue;
import org.w3c.dom.css.CSSValueList;

public class CSSUtil {
   static final Logger logger = Logger.getLogger(CSSUtil.class.getName());
   Pattern propNamePattern = null;
   Pattern propValuePattern = null;
   boolean removeImportRule = true;
   public static Pattern hyphenPrefixPattern = null;
   boolean handleHyphenPrefix = true;
   boolean removeCommentedCSS = false;
   protected boolean enableCssSyntaxStrict = false;
   CSSOMParser parser = null;
   boolean altered = false;
   public static final String ZOHOHYPHEN = "_zohohyphen_";

   public CSSUtil(Properties props) {
      if ("false".equals(props.getProperty("remove-import"))) {
         this.removeImportRule = false;
      }

      if ("false".equals(props.getProperty("handle-hyphen-prefix"))) {
         this.handleHyphenPrefix = false;
      }

      if ("true".equals(props.getProperty("remove-commented-css"))) {
         this.removeCommentedCSS = true;
      }

      if ("true".equals(props.getProperty("enable-csssyntax-strict"))) {
         this.enableCssSyntaxStrict = true;
      }

      String propNameRegexp = props.getProperty("remove-css-property");
      if (propNameRegexp != null) {
         this.propNamePattern = Pattern.compile(StringUtil.toLowerCase(propNameRegexp));
      }

      String propValueRegexp = props.getProperty("remove-css-value");
      if (propValueRegexp != null) {
         this.propValuePattern = Pattern.compile(StringUtil.toLowerCase(propValueRegexp));
      }

      String hyphenPrefixPatternStr = props.getProperty("css-hyphen-prefix");
      if (hyphenPrefixPatternStr != null) {
         hyphenPrefixPattern = Pattern.compile(hyphenPrefixPatternStr);
         logger.log(Level.FINE, "hyphenPrefixPattern  {0} ", hyphenPrefixPattern);
      }

      this.parser = new CSSOMParser(new SACParserCSS3());
      this.parser.setErrorHandler(new CSSUtil.CSSErrorHandler());
   }

   public String cleanStyleSheet(String cssString) {
      String originalString = cssString;
      cssString = cssString.trim();
      if (this.removeCommentedCSS) {
         String value = this.removeCommentedCSS(cssString);
         if (!cssString.equals(value)) {
            cssString = value;
         }
      }

      boolean hypenPrefixPresent = false;
      if (this.handleHyphenPrefix && hyphenPrefixPattern != null) {
         hypenPrefixPresent = hyphenPrefixPattern.matcher(cssString).find();
         if (hypenPrefixPresent) {
            cssString = escapePropertyHyphenPrefix(cssString);
         }
      }

      InputSource is = new InputSource(new StringReader(cssString));

      try {
         CSSStyleSheet stylesheet = this.parser.parseStyleSheet(is, null, null);
         CSSRuleList rules = stylesheet.getCssRules();

         for (int i = 0; i < rules.getLength(); i++) {
            CSSRule rule = rules.item(i);
            logger.log(Level.FINE, "cssRule  {0} ", rule);
            if (rule.getType() == 1) {
               CSSStyleRule styleRule = (CSSStyleRule)rule;
               CSSStyleDeclaration styleDec = styleRule.getStyle();
               if (this.cleanStyleDeclaration(styleDec)) {
                  this.SET_ALTERED();
               }
            } else if (this.removeImportRule && rule.getType() == 3) {
               stylesheet.deleteRule(i);
               this.SET_ALTERED();
            } else if (this.enableCssSyntaxStrict && rule.getType() == 0) {
               stylesheet.deleteRule(i);
               this.SET_ALTERED();
            }
         }

         if (this.altered) {
            String resultStr = "" + stylesheet;
            if (this.handleHyphenPrefix && hypenPrefixPresent) {
               resultStr = revertPropertyHyphenPrefix(resultStr);
            }

            return resultStr;
         } else {
            return originalString;
         }
      } catch (Throwable var11) {
         if (this.enableCssSyntaxStrict) {
            logger.log(Level.SEVERE, "Invalid StyleSheet Parse Error: {0}", var11.getMessage());
            this.SET_ALTERED();
            return null;
         } else {
            originalString = this.removeCommentedCSS ? this.removeCommentedCSS(cssString) : cssString;
            logger.log(
               Level.SEVERE,
               "Invalid StyleSheet Parse Error: {0} Returning Orig STR for NOW \n {1}",
               new Object[]{var11.getMessage(), XSSUtil.getLogString(originalString)}
            );
            return originalString;
         }
      }
   }

   public String cleanStyleDeclaration(String cssString) {
      String originalString = cssString;
      cssString = cssString.trim();
      cssString = this.removeCommentedCSS(cssString);
      boolean hypenPrefixPresent = false;
      if (this.handleHyphenPrefix && hyphenPrefixPattern != null) {
         hypenPrefixPresent = hyphenPrefixPattern.matcher(cssString).find();
         if (hypenPrefixPresent) {
            cssString = escapePropertyHyphenPrefix(cssString);
         }
      }

      InputSource is = new InputSource(new StringReader(cssString));

      try {
         CSSStyleDeclaration styleDec = this.parser.parseStyleDeclaration(is);
         if (this.cleanStyleDeclaration(styleDec)) {
            String resultStr = "" + styleDec;
            if (this.handleHyphenPrefix && hypenPrefixPresent) {
               resultStr = revertPropertyHyphenPrefix(resultStr);
            }

            return resultStr;
         } else {
            return originalString;
         }
      } catch (Throwable var7) {
         if (this.enableCssSyntaxStrict) {
            this.SET_ALTERED();
            logger.log(Level.SEVERE, "Invalid StyleDec Parse Error : {0} ", var7.getMessage());
            return null;
         } else {
            logger.log(
               Level.SEVERE,
               "Invalid StyleDec Parse Error : {0} Returning Orig STR for NOW \n{1}",
               new Object[]{var7.getMessage(), XSSUtil.getLogString(cssString)}
            );
            return cssString;
         }
      }
   }

   private boolean cleanStyleDeclaration(CSSStyleDeclaration styleDec) {
      boolean removed = false;

      for (int m = 0; m < styleDec.getLength(); m++) {
         String propName = styleDec.item(m);
         logger.log(Level.FINE, "propName {0}", propName);
         if (this.propNamePattern != null && this.propNamePattern.matcher(StringUtil.toLowerCase(propName)).find()) {
            logger.log(Level.FINE, "Removing propName{0} ", propName);
            styleDec.removeProperty(propName);
            m--;
            this.SET_ALTERED();
            removed = true;
         } else {
            CSSValue cssValue = styleDec.getPropertyCSSValue(propName);
            logger.log(Level.FINE, "propName  {0} cssValue {1}", new Object[]{propName, cssValue});
            if (cssValue.getCssValueType() == 2) {
               CSSValueList csValList = (CSSValueList)cssValue;

               for (int n = 0; n < csValList.getLength(); n++) {
                  CSSValue cssSubValue = csValList.item(n);
                  logger.log(Level.FINE, "cssSubValue {0}", cssSubValue);
                  if (this.propValuePattern != null && this.propValuePattern.matcher(StringUtil.toLowerCase(cssSubValue.getCssText())).find()) {
                     logger.log(Level.FINE, "Removing propName{0} cssSubValue{1} ", new Object[]{propName, cssSubValue});
                     styleDec.removeProperty(propName);
                     m--;
                     removed = true;
                     this.SET_ALTERED();
                     break;
                  }
               }
            } else if (this.propValuePattern != null && this.propValuePattern.matcher(StringUtil.toLowerCase(cssValue.getCssText())).find()) {
               logger.log(Level.FINE, "Removing cssValue {0}", cssValue);
               styleDec.removeProperty(propName);
               removed = true;
               this.SET_ALTERED();
               m--;
            }
         }
      }

      return removed;
   }

   public static void main(String[] args) throws Throwable {
      String buffer = "";
      boolean styleDec = false;
      CSSUtil cssUtil = null;

      for (int m = 0; m < args.length; m++) {
         if (args[m].startsWith("-p")) {
            Properties p = new Properties();
            p.load(new FileInputStream(args[m + 1]));
            cssUtil = new CSSUtil(p);
            m++;
         } else if (!args[m].startsWith("-f")) {
            if (buffer == null) {
               buffer = args[m];
            }
         } else {
            if (args[m].equals("-fd")) {
               styleDec = true;
            }

            BufferedReader reader = new BufferedReader(new InputStreamReader(new FileInputStream(args[m + 1])));
            String line = null;

            while ((line = reader.readLine()) != null) {
               buffer = buffer + line + "\n";
            }

            if (reader != null) {
               reader.close();
            }

            m++;
         }
      }

      if (styleDec) {
         logger.log(Level.INFO, "Filtered StyleDeclaration : {0}", cssUtil.cleanStyleDeclaration(buffer));
      } else {
         logger.log(Level.INFO, "Filtered StyleSheet : {0}", cssUtil.cleanStyleSheet(buffer));
      }
   }

   void SET_ALTERED() {
      if (!this.altered) {
         this.altered = true;
      }
   }

   public static String escapePropertyHyphenPrefix(String cssString) {
      if (cssString != null) {
         logger.log(Level.FINE, "INPUT  {0} ", XSSUtil.getLogString(cssString));
         cssString = cssString.replaceAll("-", "_zohohyphen_");
         logger.log(Level.FINE, "OUTPUT  {0} ", XSSUtil.getLogString(cssString));
      }

      return cssString;
   }

   public static String revertPropertyHyphenPrefix(String resultStr) {
      if (resultStr != null && resultStr.contains("_zohohyphen_")) {
         logger.log(Level.FINE, "INPUT   {0} ", XSSUtil.getLogString(resultStr));
         resultStr = resultStr.replaceAll("_zohohyphen_", "-");
         logger.log(Level.FINE, "OUTPUT   {0} ", XSSUtil.getLogString(resultStr));
      }

      return resultStr;
   }

   public String removeCommentedCSS(String elemValue) {
      String value = XSSUtil.removeComment(elemValue);
      if (value != null && !elemValue.trim().equals(value)) {
         this.SET_ALTERED();
         elemValue = value;
      }

      return elemValue;
   }

   public class CSSErrorHandler extends HandlerBase {
      public void warning(CSSParseException exception) throws CSSException {
         CSSUtil.logger.log(Level.INFO, "CSS Syntax Warning at [ line - " + exception.getLineNumber() + " : column - " + exception.getColumnNumber() + " ]");
      }

      public void error(CSSParseException exception) throws CSSException {
         CSSUtil.logger.log(Level.SEVERE, "CSS Syntax Error at [ line - " + exception.getLineNumber() + " : column - " + exception.getColumnNumber() + " ] ");
         if (!CSSUtil.this.enableCssSyntaxStrict) {
            throw exception;
         } else {
            CSSUtil.this.SET_ALTERED();
         }
      }

      public void fatalError(CSSParseException exception) throws CSSException {
         CSSUtil.logger
            .log(Level.SEVERE, "CSS Syntax Fatal Error at [ line - " + exception.getLineNumber() + " : column - " + exception.getColumnNumber() + " ]");
         throw exception;
      }
   }
}
