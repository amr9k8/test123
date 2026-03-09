package com.adventnet.iam.xss;

import java.io.ByteArrayInputStream;
import java.io.StringWriter;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.htmlunit.cyberneko.HTMLConfiguration;
import org.htmlunit.cyberneko.HTMLElements;
import org.htmlunit.cyberneko.filters.HTMLWriterFilter;
import org.htmlunit.cyberneko.xerces.xni.XNIException;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLDocumentFilter;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLErrorHandler;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLInputSource;
import org.htmlunit.cyberneko.xerces.xni.parser.XMLParseException;

public class NekoXSSFilter extends XSSFilter {
   public static Logger currentLogger = Logger.getLogger(NekoXSSFilter.class.getName());
   HTMLConfiguration htmlConfigParser = null;
   XSSElementRemover xssElementRemover = null;
   boolean skipNekoOutputEscaping = false;
   boolean handleNekoParseError = true;
   boolean enableNekoParserExceptionTrace = false;

   NekoXSSFilter() {
   }

   @Override
   void init(Properties prop, XSSFilterConfiguration xssFilterConfig) {
      super.init(prop, xssFilterConfig);
      String attributeLimit = "1000";
      this.xssElementRemover = new XSSElementRemover();
      this.xssElementRemover.xssFilterConf = this.xssFilterConfig;
      this.xssElementRemover.cssUtil = this.cssUtil;
      if (prop.containsKey("skip-neko-output-escaping")) {
         this.skipNekoOutputEscaping = "true".equalsIgnoreCase(prop.getProperty("skip-neko-output-escaping"));
      }

      if (prop.containsKey("handle-neko-parseerror")) {
         this.handleNekoParseError = "true".equalsIgnoreCase(prop.getProperty("handle-neko-parseerror"));
      }

      if (prop.containsKey("enable-neko-parser-exception-trace")) {
         this.enableNekoParserExceptionTrace = "true".equalsIgnoreCase(prop.getProperty("enable-neko-parser-exception-trace"));
      }

      if (prop.containsKey("attribute-limit")) {
         attributeLimit = prop.getProperty("attribute-limit");
      }

      if (this.htmlConfigParser == null) {
         this.htmlConfigParser = new HTMLConfiguration();
         if (this.skipNekoOutputEscaping) {
            this.htmlConfigParser.setSkipDecode(this.skipNekoOutputEscaping);
         }

         this.htmlConfigParser.setProperty("http://cyberneko.org/html/properties/names/attrs", "lower");
         this.htmlConfigParser.setProperty("http://cyberneko.org/html/properties/names/elems", "lower");
         this.htmlConfigParser.setProperty("http://cyberneko.org/html/zoho/features/attribute-limit", attributeLimit);
         this.htmlConfigParser.setFeature("http://cyberneko.org/html/features/balance-tags", xssFilterConfig.balanceHtmlTags);
         this.htmlConfigParser.setFeature("http://cyberneko.org/html/features/report-errors", this.handleNekoParseError);
         this.htmlConfigParser.setFeature("http://cyberneko.org/html/features/scanner/ignore-specified-charset", xssFilterConfig.ignoreMetaCharset);
         if (xssFilterConfig.balanceHtmlTags) {
            this.htmlConfigParser.setFeature("http://cyberneko.org/html/features/balance-tags/document-fragment", true);
         }

         this.htmlConfigParser.setFeature("http://cyberneko.org/html/features/parse-noscript-content", false);
         this.htmlConfigParser.setErrorHandler(new NekoXSSFilter.XSSErrorHandler());
      }
   }

   @Override
   public String filterXSS(String domain, String value, String encoding) {
      currentLogger.log(Level.FINE, "Neko XSS Filter started....");
      StringWriter swriter = new StringWriter();
      HTMLWriterFilter writer = null;
      if (this.skipNekoOutputEscaping) {
         writer = new UnEncodedWriter(swriter, encoding);
      } else {
         writer = new HTMLWriterFilter(swriter, encoding, new HTMLElements());
      }

      XMLDocumentFilter[] filters = new XMLDocumentFilter[]{this.xssElementRemover, writer};
      currentLogger.log(Level.FINE, "INPUT  STR = {0}", XSSUtil.getLogString(value));
      if (XSSUtil.isEnableTrustedDomainScriptTags()) {
         this.xssElementRemover.setDomain(domain);
      }

      String resString = this.filterOrBalanceHtmlContent(filters, value, encoding, swriter);
      this.setNekoXSSFilterVars();
      currentLogger.log(Level.FINE, "Neko XSS Filter ended....");
      return resString;
   }

   public String filterOrBalanceHtmlContent(XMLDocumentFilter[] filters, String resString, String encoding, StringWriter swriter) {
      this.htmlConfigParser.setProperty("http://cyberneko.org/html/properties/filters", filters);
      XMLInputSource source = new XMLInputSource(null, null, null, new ByteArrayInputStream(resString.getBytes()), encoding);

      try {
         this.htmlConfigParser.parse(source);
      } catch (Exception var10) {
         if (this.enableNekoParserExceptionTrace) {
            currentLogger.log(Level.WARNING, "Exception : ", (Throwable)var10);
         } else {
            currentLogger.log(Level.WARNING, "Exception : {0}", var10.getMessage());
         }
      } finally {
         this.htmlConfigParser.clearFilterComponents(filters);
      }

      swriter.flush();
      resString = swriter.toString();
      currentLogger.log(Level.FINE, "OUTPUT ENC STR = {0}", XSSUtil.getLogString(resString));
      return resString;
   }

   @Override
   public String balanceHTMLContent(String content, String encoding) {
      StringWriter swriter = new StringWriter();
      HTMLWriterFilter writer = null;
      if (this.skipNekoOutputEscaping) {
         writer = new UnEncodedWriter(swriter, encoding);
      } else {
         writer = new HTMLWriterFilter(swriter, encoding, new HTMLElements());
      }

      XMLDocumentFilter[] filters = new XMLDocumentFilter[]{writer};
      return this.filterOrBalanceHtmlContent(filters, content, encoding, swriter);
   }

   private void setNekoXSSFilterVars() {
      if (this.xssElementRemover != null) {
         this.altered = this.xssElementRemover.altered;
         this.removedElementsList = this.xssElementRemover.removedElementsList;
         this.cssUtil = this.xssElementRemover.cssUtil;
      }
   }

   @Override
   public void reset() {
      super.reset();
      if (this.xssElementRemover != null) {
         this.xssElementRemover.altered = false;
         this.xssElementRemover.removedElementsList = null;
         if (this.xssElementRemover.cssUtil != null) {
            this.xssElementRemover.cssUtil.altered = false;
         }
      }
   }

   public class XSSErrorHandler implements XMLErrorHandler {
      public void warning(String domain, String key, XMLParseException ex) throws XNIException {
         NekoXSSFilter.currentLogger.log(Level.FINE, "{0} ", ex.getMessage());
      }

      public void error(String domain, String key, XMLParseException ex) throws XNIException {
         NekoXSSFilter.currentLogger.log(Level.SEVERE, "{0} ", ex.getMessage());
         if (NekoXSSFilter.this.xssElementRemover != null) {
            NekoXSSFilter.this.xssElementRemover.altered = true;
         }
      }

      public void fatalError(String domain, String key, XMLParseException ex) throws XNIException {
         NekoXSSFilter.currentLogger.log(Level.SEVERE, "{0} ", ex.getMessage());
         if (NekoXSSFilter.this.xssElementRemover != null) {
            NekoXSSFilter.this.xssElementRemover.altered = true;
         }
      }
   }
}
