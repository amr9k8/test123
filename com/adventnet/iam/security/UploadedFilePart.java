package com.adventnet.iam.security;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collection;
import java.util.Locale;
import java.util.Map;
import javax.servlet.http.Part;
import org.apache.commons.fileupload.disk.DiskFileItem;
import org.apache.tomcat.util.http.fileupload.IOUtils;
import org.apache.tomcat.util.http.fileupload.ParameterParser;
import org.apache.tomcat.util.http.parser.HttpParser;

public class UploadedFilePart extends UploadedFileItem implements Part {
   UploadedFilePart(String fileName, String fieldName, String contentType) {
      super(fileName, fieldName, contentType, null);
   }

   public InputStream getInputStream() throws IOException {
      return this.isValidated() ? new FileInputStream(this.getUploadedFileForValidation()) : null;
   }

   public String getContentType() {
      return this.getDetectedContentType();
   }

   public String getName() {
      return this.getFieldName();
   }

   public String getSubmittedFileName() {
      return this.getFileName();
   }

   public long getSize() {
      return this.getFileSize();
   }

   public void write(String filePath) throws IOException {
      if (this.isValidated() && SecurityUtil.isValid(filePath)) {
         File file = new File(filePath);
         if (!file.isAbsolute()) {
            throw new IllegalArgumentException("Invalid path " + filePath);
         } else if (file.exists() && !file.delete()) {
            throw new IOException("Cannot write uploaded file to disk!");
         } else {
            BufferedInputStream in = null;
            BufferedOutputStream out = null;

            try {
               in = new BufferedInputStream(new FileInputStream(this.getUploadedFile()));
               out = new BufferedOutputStream(new FileOutputStream(file));
               IOUtils.copy(in, out);
               out.close();
            } finally {
               IOUtils.closeQuietly(in);
               IOUtils.closeQuietly(out);
            }
         }
      } else {
         throw new IOException("Part not yet validated");
      }
   }

   @Override
   public DiskFileItem getDiskFileItem() {
      return null;
   }

   public void delete() throws IOException {
      this.deleteFile();
   }

   public Collection<String> getHeaderNames() {
      return this.getHeaderFields() != null ? this.getHeaderFields().keySet() : null;
   }

   public static String getSubmittedFileName(Part part) {
      String fileName = null;
      String cd = part.getHeader("Content-Disposition");
      if (cd != null) {
         String cdl = cd.toLowerCase(Locale.ENGLISH);
         if (cdl.startsWith("form-data") || cdl.startsWith("attachment")) {
            ParameterParser paramParser = new ParameterParser();
            paramParser.setLowerCaseNames(true);
            Map<String, String> params = paramParser.parse(cd, ';');
            if (params.containsKey("filename")) {
               fileName = params.get("filename");
               if (fileName != null) {
                  if (fileName.indexOf(92) > -1) {
                     fileName = HttpParser.unquote(fileName.trim());
                  } else {
                     fileName = fileName.trim();
                  }
               } else {
                  fileName = "";
               }
            }
         }
      }

      return fileName;
   }

   // $VF: synthetic method
   // $VF: bridge method
   public Collection getHeaders(String var1) {
      return super.getHeaders(var1);
   }
}
