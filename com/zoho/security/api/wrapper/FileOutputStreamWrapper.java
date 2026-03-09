package com.zoho.security.api.wrapper;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.AccessDeniedException;

public class FileOutputStreamWrapper extends FileOutputStream {
   public FileOutputStreamWrapper(String path, FileAccessVerify fav) throws AccessDeniedException, IOException {
      super(fav.getAccessVerifiedFile(path));
   }

   public FileOutputStreamWrapper(File file, FileAccessVerify fav) throws AccessDeniedException, IOException {
      super(fav.getAccessVerifiedFile(file));
   }
}
