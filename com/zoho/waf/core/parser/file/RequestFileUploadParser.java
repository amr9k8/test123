package com.zoho.waf.core.parser.file;

import com.zoho.waf.core.parser.IterativeParser;
import com.zoho.waf.core.parser.error.ParseErrorCode;
import com.zoho.waf.core.parser.error.ParseException;
import com.zoho.waf.core.type.def.HttpRequestDefinition;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import org.apache.commons.fileupload.FileItemIterator;
import org.apache.commons.fileupload.FileUploadException;
import org.apache.commons.fileupload.disk.DiskFileItemFactory;
import org.apache.commons.fileupload.servlet.ServletFileUpload;

public class RequestFileUploadParser implements IterativeParser {
   private InputStream inputStream;
   private HttpRequestDefinition request;
   private File uploadDirectory;
   private FileItemIterator iter;

   public RequestFileUploadParser(File uploadDirectory, HttpRequestDefinition request) throws IOException {
      this.uploadDirectory = uploadDirectory;
      this.request = request;
      this.inputStream = request.getInputStream();
   }

   @Override
   public Object parse() throws ParseException {
      DiskFileItemFactory factory = new DiskFileItemFactory(0, this.uploadDirectory);
      ServletFileUpload upload = new ServletFileUpload(factory);
      upload.setSizeMax(-2147483648L);
      upload.setFileSizeMax(1073741824L);

      try {
         this.iter = upload.getItemIterator(new WAFRequestContext(this.request));
         return this;
      } catch (IOException | FileUploadException var4) {
         throw new ParseException(ParseErrorCode.FILE_PARSING_FAILED, var4);
      }
   }

   @Override
   public boolean hasNext() throws ParseException {
      try {
         return this.iter.hasNext();
      } catch (IOException | FileUploadException var2) {
         throw new ParseException(ParseErrorCode.FILE_PARSING_FAILED, var2);
      }
   }

   public WAFFileItemFormData next() throws ParseException {
      try {
         return new WAFFileItemFormData(this.iter.next());
      } catch (IOException | FileUploadException var2) {
         throw new ParseException(ParseErrorCode.FILE_PARSING_FAILED, var2);
      }
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object next() throws Exception {
      return this.next();
   }
}
