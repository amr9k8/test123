package com.zoho.toolkit.commons.archive;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Function;
import lombok.NonNull;

interface Archiver<CA extends CompressArchive<A>, EA extends ExtractArchive<A>, A> extends Algorithm<A> {
   void compress(@NonNull CA var1) throws Exception;

   void extract(@NonNull EA var1) throws Exception;

   boolean isPasswordCorrect(@NonNull Path var1, @NonNull char[] var2) throws Exception;

   boolean isPasswordCorrect(@NonNull Path var1, @NonNull char[] var2, @NonNull List<String> var3) throws Exception;

   boolean isEntryExists(@NonNull Path var1, @NonNull String var2) throws Exception;

   boolean isEncrypted(@NonNull Path var1) throws Exception;

   boolean isEncrypted(@NonNull Path var1, @NonNull List<String> var2) throws Exception;

   List<Entry> getArchiveEntries(@NonNull Path var1) throws Exception;

   <R> R readEntry(@NonNull Path var1, @NonNull String var2, @NonNull Function<Path, R> var3) throws Exception;

   <R> R readEntry(@NonNull Path var1, @NonNull String var2, @NonNull char[] var3, @NonNull Function<Path, R> var4) throws Exception;
}
