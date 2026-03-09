package com.zoho.toolkit.commons.archive;

import java.nio.file.Path;
import java.util.List;

interface ExtractArchive<A> extends Algorithm<A> {
   Path archiveFile();

   Path destination();

   char[] password();

   List<String> entriesToInclude();
}
