package com.zoho.toolkit.commons.archive;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import lombok.NonNull;

public class ZipArchiver extends AbstractArchiver<ZipCompress, ZipExtract, Zip> implements Zip {
   private static final String DELIMITER_1 = "ERROR: Wrong password :";

   protected ZipArchiver(Path sevenZBinary, boolean search) {
      super(sevenZBinary, search, charSequence -> {
         return charSequence.toString().contains("ERROR: Wrong password :");
      });
   }

   public void compress(@NonNull ZipCompress compressArchive) throws Exception {
      Objects.requireNonNull(compressArchive, "compressArchive is marked non-null but is null");
      this.checkForCompress(compressArchive);
      List<String> command = new ArrayList<>();
      command.add(String.valueOf(this.sevenZBinary));
      this.compress(
         command,
         compressArchive.archiveFile(),
         compressArchive.baseDirectory(),
         this.algorithm(),
         compressArchive.entriesToInclude(),
         compressArchive.entriesToExclude(),
         compressArchive.entriesToIncludeRecursively(),
         compressArchive.entriesToExcludeRecursively(),
         compressArchive.baseDirInclusion(),
         compressArchive.password(),
         false
      );
      boolean isCopy = compressArchive.method().equals(ZipCompress.Method.Copy);
      command.add(isCopy ? "-mx=0" : "-mx=" + compressArchive.level().level());
      command.add("-m" + compressArchive.level().level() + "=" + compressArchive.method());
      command.add("-mem=" + compressArchive.encryptionMethod());
      if (compressArchive.noOfThreads() != -1) {
         command.add("-mmt=" + compressArchive.noOfThreads());
      }

      this.executeCompress(command, compressArchive);
   }

   public void extract(@NonNull ZipExtract extractArchive) throws Exception {
      Objects.requireNonNull(extractArchive, "extractArchive is marked non-null but is null");
      this.extract(
         extractArchive,
         extractArchive.entriesToExclude(),
         extractArchive.entriesToIncludeRecursively(),
         extractArchive.entriesToExcludeRecursively(),
         extractArchive.noOfThreads()
      );
   }

   protected ZipExtract extractArchive(Path archiveFile, String entry, char[] password, Path tempDir) {
      return ZipExtract.builder().archiveFile(archiveFile).destination(tempDir).entriesToInclude(Collections.singletonList(entry)).password(password).build();
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected ExtractArchive extractArchive(Path var1, String var2, char[] var3, Path var4) throws Exception {
      return this.extractArchive(var1, var2, var3, var4);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object readEntry(@NonNull Path var1, @NonNull String var2, @NonNull Function var3) throws Exception {
      return super.readEntry(var1, var2, var3);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object readEntry(@NonNull Path var1, @NonNull String var2, @NonNull char[] var3, @NonNull Function var4) throws Exception {
      return super.readEntry(var1, var2, var3, var4);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public boolean isEntryExists(@NonNull Path var1, @NonNull String var2) throws Exception {
      return super.isEntryExists(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public boolean isEncrypted(@NonNull Path var1, @NonNull List var2) throws Exception {
      return super.isEncrypted(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public boolean isEncrypted(@NonNull Path var1) throws Exception {
      return super.isEncrypted(var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public boolean isPasswordCorrect(@NonNull Path var1, @NonNull char[] var2, @NonNull List var3) throws Exception {
      return super.isPasswordCorrect(var1, var2, var3);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public List getArchiveEntries(@NonNull Path var1) throws Exception {
      return super.getArchiveEntries(var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public boolean isPasswordCorrect(@NonNull Path var1, @NonNull char[] var2) throws Exception {
      return super.isPasswordCorrect(var1, var2);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public void extract(@NonNull ExtractArchive var1) throws Exception {
      this.extract((ZipExtract)var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public void compress(@NonNull CompressArchive var1) throws Exception {
      this.compress((ZipCompress)var1);
   }
}
