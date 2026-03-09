package com.zoho.security.api.wrapper;

import java.io.File;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.AccessDeniedException;

public class FileReaderWrapper extends FileReader {
   public FileReaderWrapper(String path, FileAccessVerify fav) throws AccessDeniedException, IOException {
      super(fav.getAccessVerifiedFile(path));
   }

   public FileReaderWrapper(File file, FileAccessVerify fav) throws AccessDeniedException, IOException {
      super(fav.getAccessVerifiedFile(file));
   }
}
