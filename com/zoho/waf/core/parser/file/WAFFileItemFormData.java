package com.zoho.waf.core.parser.file;

import com.zoho.waf.core.type.FormData;
import java.io.IOException;
import org.apache.commons.fileupload.FileItemStream;

public class WAFFileItemFormData extends FormData {
   private FileItemStream fileItem;

   public WAFFileItemFormData(FileItemStream fileItem) {
      this.fileItem = fileItem;
      this.fieldName = fileItem.getFieldName();
      this.fileName = fileItem.getName();
      this.contentType = fileItem.getContentType();

      try {
         this.inputStream = fileItem.openStream();
      } catch (IOException var3) {
         throw new RuntimeException(var3);
      }
   }
}
