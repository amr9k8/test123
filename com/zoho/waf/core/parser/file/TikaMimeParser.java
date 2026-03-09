package com.zoho.waf.core.parser.file;

import com.zoho.waf.core.parser.MimeParser;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.util.TikaUtil;
import java.io.InputStream;
import java.util.logging.Level;
import java.util.logging.Logger;

public class TikaMimeParser extends MimeParser {
   private static final Logger LOGGER = Logger.getLogger(TikaMimeParser.class.getName());
   private InputStream inputStream;
   private String mimeType;

   public TikaMimeParser(InputStream inputStream, String fileName) {
      super(inputStream, fileName);
   }

   @Override
   public Object parse() throws Exception {
      this.mimeType = TikaUtil.getTikaInstance().detect(this.inputStream, this.fileName);
      return this;
   }

   @Override
   public String getMimeType() throws ParseException {
      if (this.mimeType == null) {
         try {
            this.parse();
         } catch (Exception var2) {
            LOGGER.log(Level.SEVERE, "Mime parsing error", (Throwable)var2);
            throw new ParseException(ParseErrorCode.FILE_PARSING_FAILED, var2);
         }
      }

      return this.mimeType;
   }
}
