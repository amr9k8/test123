package com.zoho.security.api.wrapper;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.AccessDeniedException;

public class RandomAccessFileWrapper extends RandomAccessFile {
   public RandomAccessFileWrapper(String name, String mode, FileAccessVerify fav) throws AccessDeniedException, IOException {
      super(fav.getAccessVerifiedFile(name), mode);
   }

   public RandomAccessFileWrapper(File file, String mode, FileAccessVerify fav) throws AccessDeniedException, IOException {
      super(fav.getAccessVerifiedFile(file), mode);
   }
}
