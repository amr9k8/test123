package com.zoho.security.api.wrapper;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.AccessDeniedException;

public class FileWriterWrapper extends FileWriter {
   public FileWriterWrapper(String path, FileAccessVerify fav) throws AccessDeniedException, IOException {
      super(fav.getAccessVerifiedFile(path));
   }

   public FileWriterWrapper(String fileName, boolean append, FileAccessVerify fav) throws AccessDeniedException, IOException {
      super(fav.getAccessVerifiedFile(fileName), append);
   }

   public FileWriterWrapper(File file, FileAccessVerify fav) throws AccessDeniedException, IOException {
      super(fav.getAccessVerifiedFile(file));
   }

   public FileWriterWrapper(File file, boolean append, FileAccessVerify fav) throws AccessDeniedException, IOException {
      super(fav.getAccessVerifiedFile(file), append);
   }
}
