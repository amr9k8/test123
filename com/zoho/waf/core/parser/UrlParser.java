package com.zoho.waf.core.parser;

import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.type.Domain;
import com.zoho.waf.core.type.Url;
import java.net.URL;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

public class UrlParser implements Parser {
   private static final Logger LOGGER = Logger.getLogger(UrlParser.class.getName());
   private String url;

   public UrlParser(String url) {
      this.url = url;
   }

   @Override
   public Object parse() throws Exception {
      try {
         String urlStr = this.url;
         boolean isSchemeAvailable = true;
         int syntaxIndex = urlStr.indexOf("://");
         if (syntaxIndex == -1 || syntaxIndex > 10) {
            isSchemeAvailable = false;
            urlStr = "https://" + urlStr;
         }

         URL uri = new URL(urlStr);
         String scheme = null;
         if (isSchemeAvailable) {
            scheme = uri.getProtocol();
         }

         String domain = uri.getHost();
         String path = uri.getPath();
         int port = uri.getPort();
         return this.getNewUrlInstance(this.url, scheme, domain, port, path, null, null);
      } catch (Exception var9) {
         LOGGER.log(Level.SEVERE, "Exception while parsing the url : {0}, message : {1}", new Object[]{this.url, var9});
         throw new ParseException(ParseErrorCode.ERROR_INPUT_PARSING_FAILED, var9);
      }
   }

   protected Url getNewUrlInstance(String url, String scheme, String domain, int port, String path, Map<String, String[]> queryString, String fragment) {
      return new Url(url, scheme, new Domain(domain), port, path, queryString, fragment);
   }
}
