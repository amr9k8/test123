package com.zoho.waf.core.parser;

import com.zoho.waf.core.parser.error.ParseException;
import java.io.InputStream;

public abstract class MimeParser implements Parser {
   protected InputStream inputStream;
   protected String fileName;

   public MimeParser(InputStream inputStream, String fileName) {
      this.inputStream = inputStream;
      this.fileName = fileName;
   }

   @Override
   public abstract Object parse() throws Exception;

   public abstract String getMimeType() throws ParseException;
}
