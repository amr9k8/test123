package com.zoho.toolkit.commons.archive;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import lombok.NonNull;

public class SevenZipArchiver extends AbstractArchiver<SevenZipCompress, SevenZipExtract, SevenZip> implements SevenZip {
   private static final String DELIMITER_1 = "Cannot open encrypted archive. Wrong password?";
   private static final String DELIMITER_2 = "Data Error in encrypted file. Wrong password?";

   protected SevenZipArchiver(Path sevenZBinary, boolean search) {
      super(sevenZBinary, search, charSequence -> {
         String content = charSequence.toString();
         return content.contains("Cannot open encrypted archive. Wrong password?") || content.contains("Data Error in encrypted file. Wrong password?");
      });
   }

   public void compress(@NonNull SevenZipCompress compressArchive) throws Exception {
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
         compressArchive.encryptHeader()
      );
      command.add("-m0=" + compressArchive.method());
      command.add("-mx=" + compressArchive.level().level());
      if (compressArchive.noOfThreads() != -1) {
         command.add("-mmt=" + compressArchive.noOfThreads());
      }

      if (compressArchive.memoryPercentage() != -1) {
         command.add("-mmemuse=p" + compressArchive.memoryPercentage());
      }

      this.executeCompress(command, compressArchive);
   }

   public void extract(@NonNull SevenZipExtract extractArchive) throws Exception {
      Objects.requireNonNull(extractArchive, "extractArchive is marked non-null but is null");
      super.extract(
         extractArchive,
         extractArchive.entriesToExclude(),
         extractArchive.entriesToIncludeRecursively(),
         extractArchive.entriesToExcludeRecursively(),
         extractArchive.noOfThreads()
      );
   }

   protected SevenZipExtract extractArchive(Path archiveFile, String entry, char[] password, Path tempDir) {
      return SevenZipExtract.builder()
         .archiveFile(archiveFile)
         .destination(tempDir)
         .entriesToInclude(Collections.singletonList(entry))
         .password(password)
         .build();
   }

   public boolean isEntryExists(@NonNull Path archiveFile, @NonNull String entryNameWithPackage, @NonNull char[] password) throws Exception {
      Objects.requireNonNull(archiveFile, "archiveFile is marked non-null but is null");
      Objects.requireNonNull(entryNameWithPackage, "entryNameWithPackage is marked non-null but is null");
      Objects.requireNonNull(password, "password is marked non-null but is null");
      return this.internalIsEntryExists(archiveFile, entryNameWithPackage, password);
   }

   public List<Entry> getArchiveEntries(@NonNull Path archiveFile, @NonNull char[] password) throws Exception {
      Objects.requireNonNull(archiveFile, "archiveFile is marked non-null but is null");
      Objects.requireNonNull(password, "password is marked non-null but is null");
      return this.readEntries(archiveFile, password);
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
      this.extract((SevenZipExtract)var1);
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public void compress(@NonNull CompressArchive var1) throws Exception {
      this.compress((SevenZipCompress)var1);
   }
}
