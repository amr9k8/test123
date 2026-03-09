package com.zoho.security.api.wrapper;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.file.AccessDeniedException;

public class FileWrapper extends File {
   public FileWrapper(String pathname, FileAccessVerify fav) throws AccessDeniedException, IOException {
      super(pathname);
      fav.getAccessVerifiedFile(this);
   }

   public FileWrapper(String parent, String child, FileAccessVerify fav) throws AccessDeniedException, IOException {
      super(parent, child);
      fav.getAccessVerifiedFile(this);
   }

   public FileWrapper(File parent, String child, FileAccessVerify fav) throws AccessDeniedException, IOException {
      super(parent, child);
      fav.getAccessVerifiedFile(this);
   }

   public FileWrapper(URI uri, FileAccessVerify fav) throws AccessDeniedException, IOException {
      super(uri);
      fav.getAccessVerifiedFile(this);
   }
}
