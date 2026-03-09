package com.zoho.security.api.wrapper;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.nio.file.AccessDeniedException;

public class FileInputStreamWrapper extends FileInputStream {
   public FileInputStreamWrapper(String path, FileAccessVerify fav) throws AccessDeniedException, IOException {
      super(fav.getAccessVerifiedFile(path));
   }

   public FileInputStreamWrapper(File file, FileAccessVerify fav) throws AccessDeniedException, IOException {
      super(fav.getAccessVerifiedFile(file));
   }
}
