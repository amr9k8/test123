package com.zoho.toolkit.commons.archive;

import java.nio.file.Path;
import java.util.List;

interface CompressArchive<A> extends Algorithm<A> {
   Path archiveFile();

   Path baseDirectory();

   BaseDirInclusion baseDirInclusion();

   List<String> entriesToInclude();

   char[] password();
}
