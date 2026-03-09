package com.zoho.toolkit.commons.archive;

import com.zoho.toolkit.commons.OSUtil;
import com.zoho.toolkit.commons.file.NIOHandler;
import com.zoho.toolkit.commons.internal.process.ContentHandler;
import com.zoho.toolkit.commons.internal.process.ContentHandlers;
import com.zoho.toolkit.commons.internal.process.ErrorState;
import com.zoho.toolkit.commons.internal.process.Exec;
import com.zoho.toolkit.commons.internal.process.JavaProcessExecutor;
import com.zoho.toolkit.commons.internal.process.ProcessResult;
import com.zoho.toolkit.commons.internal.process.StreamHandler;
import com.zoho.toolkit.commons.internal.process.StreamHandlers;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import lombok.Generated;
import lombok.NonNull;

abstract class AbstractArchiver<CA extends CompressArchive<A>, EA extends ExtractArchive<A>, A> implements Archiver<CA, EA, A> {
   @Generated
   private static final Logger LOGGER = Logger.getLogger(AbstractArchiver.class.getName());
   protected final Path sevenZBinary;
   private final Predicate<? extends CharSequence> fatalPredicate;

   protected AbstractArchiver(Path sevenZBinary, boolean search, Predicate<? extends CharSequence> fatalPredicate) {
      this.fatalPredicate = fatalPredicate;
      this.sevenZBinary = search ? sevenZBinaryLocation(sevenZBinary) : sevenZBinary;
      if (!OSUtil.isWindows()) {
         Set<PosixFilePermission> perms = new HashSet<>();
         perms.add(PosixFilePermission.OWNER_READ);
         perms.add(PosixFilePermission.OWNER_WRITE);
         perms.add(PosixFilePermission.OWNER_EXECUTE);
         perms.add(PosixFilePermission.GROUP_READ);
         perms.add(PosixFilePermission.OTHERS_READ);

         try {
            Files.setPosixFilePermissions(this.sevenZBinary, perms);
         } catch (IOException var6) {
            throw new UncheckedIOException(var6);
         }
      }
   }

   static Path sevenZBinaryLocation(Path sevenZBinary) {
      boolean is64Bit = Integer.parseInt(System.getProperty("sun.arch.data.model")) == 64;
      switch (OSUtil.currentOS()) {
         case Windows:
            return sevenZBinary.resolve("windows").resolve(is64Bit ? "x86-64" : "x86").resolve("7za.exe");
         case Linux:
            return sevenZBinary.resolve("linux").resolve(is64Bit ? "x86-64" : "x86").resolve("7zzs");
         default:
            return sevenZBinary.resolve("mac").resolve("7zz");
      }
   }

   private static String hidePassword(List<String> commands) {
      return OSUtil.isWindows() ? commands.toString() : commands.stream().map(s -> {
         return s.startsWith("-p") ? "-p****" : s;
      }).collect(Collectors.joining(" "));
   }

   protected void checkForCompress(CA compressArchive) throws Exception {
      Path archiveFile = compressArchive.archiveFile();

      try {
         Files.createDirectories(archiveFile.getParent());
      } catch (IOException var4) {
         throw new UncheckedIOException(var4);
      }

      if (Files.exists(archiveFile)) {
         LOGGER.log(Level.INFO, "Checking is header encryption enabled for archive {0}", archiveFile);
         boolean isHeaderEncrypted = !this.listEntries(archiveFile);
         if (isHeaderEncrypted) {
            LOGGER.log(Level.INFO, "Checking password for file {0}", archiveFile);
            this.checkFile(archiveFile, compressArchive.password(), new ArrayList<>());
         }
      }
   }

   private boolean listEntries(Path archiveFile) throws Exception {
      List<String> command = new ArrayList<>();
      command.add(String.valueOf(this.sevenZBinary));
      command.add("l");
      command.add(String.valueOf(archiveFile));
      command.add("-p");
      ProcessResult<Void> result = Exec.<Void>builder(command).logResult(LOGGER).commandLogger(cmds -> {
         LOGGER.log(Level.INFO, "Going to execute process :: {0}", hidePassword(cmds));
      }).streamHandler(() -> {
         return StreamHandlers.builder().contentHandler(ContentHandlers.logContentHandler(LOGGER)).fatalError(charSequence -> {
            return charSequence.toString().contains("Date ");
         }).build();
      }).executor(new JavaProcessExecutor<Void>() {
         @Override
         protected ProcessResult<Void> executeAndCheckContent(Process process, Exec<Void> exec) throws InterruptedException {
            StreamHandler<? extends Void> streamHandler = exec.streamHandler().get().get();
            streamHandler.onInputStream(process::getInputStream);
            int exitValue = process.waitFor();
            boolean cleanup = this.processCleanup(process, streamHandler, exec);
            return new ProcessResult<>(exitValue, streamHandler.errorState().errorState(), cleanup, null);
         }
      }).build().execute();
      return result.errorState() == ErrorState.STATE.ERROR_FATAL;
   }

   private void checkFile(Path archiveFile, char[] password, List<String> entriesToInclude) throws Exception {
      if (!this.internalIsPasswordCorrect(archiveFile, password, entriesToInclude)) {
         String message;
         if (password == null) {
            message = "Password is not provided for encrypted archive file [" + archiveFile + "]";
         } else {
            message = "Provided password is not correct for the archive file [" + archiveFile + "]";
         }

         throw new IllegalArgumentException(message);
      }
   }

   protected void compress(
      List<String> command,
      Path archiveFile,
      Path baseDirectory,
      String algorithm,
      List<String> entriesToInclude,
      List<String> entriesToExclude,
      List<String> entriesToIncludeRecursively,
      List<String> entriesToExcludeRecursively,
      BaseDirInclusion baseDirInclusion,
      char[] archivePassword,
      boolean encryptHeader
   ) {
      command.add("a");
      command.add(String.valueOf(archiveFile));
      if (algorithm.equals("7z")) {
         command.add("-t7z");
         if (encryptHeader) {
            command.add("-mhe");
         }
      } else if (algorithm.equals("zip")) {
         command.add("-tzip");
      }

      switch (baseDirInclusion) {
         case SELECTIVE:
            entriesToInclude.forEach(file -> {
               command.add("-i!" + file);
            });
            entriesToIncludeRecursively.forEach(file -> {
               command.add("-ir!" + file);
            });
            break;
         case ONLY_FILES:
            command.add(baseDirectory + File.separator + "*");
            break;
         default:
            command.add(String.valueOf(baseDirectory));
      }

      entriesToExclude.forEach(file -> {
         command.add("-x!" + file);
      });
      entriesToExcludeRecursively.forEach(file -> {
         command.add("-xr!" + file);
      });
      this.handlePasswordForCompress(command, archivePassword);
      command.add("-sae");
   }

   protected List<String> newCommand(List<String> command) {
      return command;
   }

   protected void executeCompress(List<String> command, CA compressArchive) throws Exception {
      List<String> newCommand = this.newCommand(command);
      ProcessResult<Void> result = Exec.<Void>builder(newCommand)
         .logResult(LOGGER)
         .commandLogger(cmds -> {
            LOGGER.log(Level.INFO, "Going to execute process :: {0}", hidePassword(cmds));
         })
         .directory(compressArchive.baseDirectory())
         .streamHandler(
            () -> {
               return StreamHandlers.builder()
                  .outputContent(this.passwordContentForCompress(compressArchive.password(), compressArchive.archiveFile()))
                  .contentHandler(ContentHandlers.logContentHandler(LOGGER))
                  .build();
            }
         )
         .build()
         .execute();
      if (result.exitValue() != 0) {
         throw new IllegalStateException("Exception while compressing archive with exit value " + result.exitValue());
      }
   }

   private String passwordContentForCompress(char[] archivePassword, Path archiveFile) {
      if (!OSUtil.isUnix() && archivePassword != null) {
         String newPassword = String.valueOf(archivePassword);
         if (Files.exists(archiveFile)) {
            newPassword = newPassword + System.lineSeparator() + newPassword;
         }

         return newPassword;
      } else {
         return null;
      }
   }

   private void handlePasswordForCompress(List<String> command, char[] password) {
      if (password != null) {
         command.add(OSUtil.isWindows() ? "-p" : "-p" + String.valueOf(password));
      }
   }

   private void handlePasswordForExtract(List<String> command, char[] password) {
      if (password == null) {
         command.add("-p");
      } else if (OSUtil.isUnix()) {
         command.add("-p" + String.valueOf(password));
      }
   }

   protected void extract(
      @NonNull EA extractArchive,
      List<String> entriesToExclude,
      List<String> entriesToIncludeRecursively,
      List<String> entriesToExcludeRecursively,
      int noOfThreads
   ) throws Exception {
      Objects.requireNonNull(extractArchive, "extractArchive is marked non-null but is null");
      this.checkFile(extractArchive.archiveFile(), extractArchive.password(), extractArchive.entriesToInclude());
      if (extractArchive.password() != null && !this.isEncrypted(extractArchive.archiveFile())) {
         throw new IllegalArgumentException("UnEncrypted Archive. So Password not needed");
      } else {
         Files.createDirectories(extractArchive.destination());
         List<String> command = new ArrayList<>();
         command.add(String.valueOf(this.sevenZBinary));
         command.add("x");
         command.add(extractArchive.archiveFile().toString());
         command.add("-y");
         command.add("-o" + extractArchive.destination());
         this.handlePasswordForExtract(command, extractArchive.password());
         if (noOfThreads != -1) {
            command.add("-mmt=" + noOfThreads);
         }

         extractArchive.entriesToInclude().forEach(file -> {
            command.add("-i!" + file);
         });
         entriesToExclude.forEach(file -> {
            command.add("-x!" + file);
         });
         entriesToIncludeRecursively.forEach(file -> {
            command.add("-ir!" + file);
         });
         entriesToExcludeRecursively.forEach(file -> {
            command.add("-xr!" + file);
         });
         List<String> newCommand = this.newCommand(command);
         ProcessResult<Void> result = Exec.<Void>builder(newCommand)
            .logResult(LOGGER)
            .commandLogger(cmds -> {
               LOGGER.log(Level.INFO, "Going to execute process :: {0}", hidePassword(cmds));
            })
            .directory(extractArchive.destination())
            .streamHandler(
               () -> {
                  return StreamHandlers.builder()
                     .outputContent(this.passwordContentForExtract(extractArchive.password()))
                     .contentHandler(ContentHandlers.logContentHandler(LOGGER))
                     .build();
               }
            )
            .build()
            .execute();
         if (result.exitValue() == 2) {
            throw new IllegalStateException("Cannot extract since it contains different password entries");
         } else if (result.exitValue() != 0 && result.exitValue() != 2) {
            throw new IllegalStateException("Execute process failed with exit value : " + result.exitValue());
         }
      }
   }

   private String passwordContentForExtract(char[] password) {
      return !OSUtil.isUnix() && password != null ? String.valueOf(password) : null;
   }

   @Override
   public boolean isPasswordCorrect(@NonNull Path archiveFile, @NonNull char[] password) throws Exception {
      Objects.requireNonNull(archiveFile, "archiveFile is marked non-null but is null");
      Objects.requireNonNull(password, "password is marked non-null but is null");
      return this.internalIsPasswordCorrect(archiveFile, password, null);
   }

   @Override
   public List<Entry> getArchiveEntries(@NonNull Path archiveFile) throws Exception {
      Objects.requireNonNull(archiveFile, "archiveFile is marked non-null but is null");
      return this.readEntries(archiveFile, null);
   }

   protected List<Entry> readEntries(Path archiveFile, char[] password) throws Exception {
      List<String> command = new ArrayList<>();
      command.add(String.valueOf(this.sevenZBinary));
      command.add("l");
      command.add(String.valueOf(archiveFile));
      command.add("-slt");
      if (password != null) {
         command.add("-p" + String.valueOf(password));
      } else {
         command.add("-p");
      }

      List<Entry> list = new ArrayList<>();
      EntryImpl.EntryImplBuilder builder = EntryImpl.builder();
      Exec.<Void>builder(command).logResult(LOGGER).commandLogger(cmds -> {
         LOGGER.log(Level.INFO, "Going to execute process :: {0}", hidePassword(cmds));
      }).streamHandler(() -> {
         return StreamHandlers.builder().contentHandler(ContentHandlers.logContentHandler(LOGGER).andThen(new ContentHandler<Void>() {
            @Override
            public void onInputContent(String content) {
               if (content.contains("Path = ")) {
                  builder.entryName(content.substring(7));
               } else if (content.contains("Encrypted = ")) {
                  builder.isEncrypted(content.contains("+"));
                  list.add(builder.build());
               }
            }

            @Override
            public void onErrorContent(String content) {
            }

            public Void result() {
               return null;
            }

            // $VF: synthetic method
            // $VF: bridge method
            @Override
            public Object result() {
               return this.result();
            }
         }, (unused, unused2) -> {
            return unused;
         })).build();
      }).executor(new JavaProcessExecutor<Void>() {
         @Override
         protected ProcessResult<Void> executeAndCheckContent(Process process, Exec<Void> exec) throws InterruptedException {
            StreamHandler<? extends Void> streamHandler = exec.streamHandler().get().get();
            streamHandler.onOutputStream(process::getOutputStream);
            streamHandler.onInputStream(process::getInputStream);
            int exitValue = process.waitFor();
            boolean cleanup = this.processCleanup(process, streamHandler, exec);
            return new ProcessResult<>(exitValue, streamHandler.errorState().errorState(), cleanup, null);
         }
      }).build().execute();
      return list;
   }

   @Override
   public boolean isPasswordCorrect(@NonNull Path archiveFile, @NonNull char[] password, @NonNull List<String> entry) throws Exception {
      Objects.requireNonNull(archiveFile, "archiveFile is marked non-null but is null");
      Objects.requireNonNull(password, "password is marked non-null but is null");
      Objects.requireNonNull(entry, "entry is marked non-null but is null");
      return this.internalIsPasswordCorrect(archiveFile, password, entry);
   }

   @Override
   public boolean isEncrypted(@NonNull Path archiveFile) throws Exception {
      Objects.requireNonNull(archiveFile, "archiveFile is marked non-null but is null");
      return !this.internalIsPasswordCorrect(archiveFile, null, null);
   }

   @Override
   public boolean isEncrypted(@NonNull Path archiveFile, @NonNull List<String> entry) throws Exception {
      Objects.requireNonNull(archiveFile, "archiveFile is marked non-null but is null");
      Objects.requireNonNull(entry, "entry is marked non-null but is null");
      return !this.internalIsPasswordCorrect(archiveFile, null, entry);
   }

   private boolean internalIsPasswordCorrect(Path archiveFile, char[] password, List<String> entries) throws Exception {
      if (!Files.exists(archiveFile)) {
         throw new IllegalArgumentException("ArchiveFile doesn't exists.");
      } else {
         List<String> command = new ArrayList<>();
         command.add(this.sevenZBinary.toString());
         command.add("t");
         command.add(String.valueOf(archiveFile));
         if (entries != null && !entries.isEmpty()) {
            command.addAll(entries);
         }

         this.handlePasswordForExtract(command, password);
         List<String> newCommand = this.newCommand(command);
         ProcessResult<Void> result = Exec.<Void>builder(newCommand)
            .logResult(LOGGER)
            .commandLogger(cmds -> {
               LOGGER.log(Level.INFO, "Going to execute process :: {0}", hidePassword(cmds));
            })
            .streamHandler(
               () -> {
                  return StreamHandlers.builder()
                     .contentHandler(ContentHandlers.logContentHandler(LOGGER))
                     .outputContent(this.passwordContentForExtract(password))
                     .fatalError(this.fatalPredicate)
                     .build();
               }
            )
            .executor(new JavaProcessExecutor<Void>() {
               @Override
               protected ProcessResult<Void> executeAndCheckContent(Process process, Exec<Void> exec) throws InterruptedException {
                  StreamHandler<? extends Void> streamHandler = exec.streamHandler().get().get();
                  streamHandler.onOutputStream(process::getOutputStream);
                  streamHandler.onInputStream(process::getInputStream);
                  int exitValue = process.waitFor();
                  boolean cleanup = this.processCleanup(process, streamHandler, exec);
                  return new ProcessResult<>(exitValue, streamHandler.errorState().errorState(), cleanup, null);
               }
            })
            .build()
            .execute();
         return result.errorState() == ErrorState.STATE.NO_ERROR;
      }
   }

   @Override
   public boolean isEntryExists(@NonNull Path archiveFile, @NonNull String entry) throws Exception {
      Objects.requireNonNull(archiveFile, "archiveFile is marked non-null but is null");
      Objects.requireNonNull(entry, "entry is marked non-null but is null");
      return this.internalIsEntryExists(archiveFile, entry, null);
   }

   protected boolean internalIsEntryExists(Path archiveFile, String entryNameWithPackage, char[] password) throws Exception {
      if (entryNameWithPackage.isEmpty()) {
         throw new IllegalArgumentException("Entry need not to be empty");
      } else {
         List<String> command = new ArrayList<>();
         command.add(this.sevenZBinary.toString());
         command.add("l");
         command.add(String.valueOf(archiveFile));
         command.add("-slt");
         command.add(entryNameWithPackage);
         this.handlePasswordForExtract(command, password);
         List<String> newCommand = this.newCommand(command);
         AtomicBoolean isEncrypted = new AtomicBoolean(false);
         ProcessResult<Void> processResult = Exec.<Void>builder(newCommand).logResult(LOGGER).commandLogger(cmds -> {
            LOGGER.log(Level.INFO, "Going to execute process :: {0}", hidePassword(cmds));
         }).streamHandler(() -> {
            return StreamHandlers.builder().contentHandler(ContentHandlers.logContentHandler(LOGGER).andThen(new ContentHandler<Void>() {
               @Override
               public void onInputContent(String content) {
                  if (content.contains("Encrypted = ")) {
                     isEncrypted.set(true);
                  }
               }

               @Override
               public void onErrorContent(String content) {
               }

               public Void result() {
                  return null;
               }

               // $VF: synthetic method
               // $VF: bridge method
               @Override
               public Object result() {
                  return this.result();
               }
            }, (unused, unused2) -> {
               return unused;
            })).outputContent(this.passwordContentForExtract(password)).fatalError(this.fatalPredicate).build();
         }).build().execute();
         if (processResult.exitValue() == 0) {
            return isEncrypted.get();
         } else if (processResult.errorState().equals(ErrorState.STATE.ERROR_FATAL)) {
            throw new RuntimeException("Cannot open encrypted archive. Wrong password");
         } else if (processResult.exitValue() == 2) {
            throw new RuntimeException("Failed to execute for a wrong path");
         } else {
            throw new RuntimeException("Exception occurred.check the logs.");
         }
      }
   }

   @Override
   public <R> R readEntry(@NonNull Path archiveFile, @NonNull String entry, @NonNull char[] password, @NonNull Function<Path, R> functionToRead) throws Exception {
      Objects.requireNonNull(archiveFile, "archiveFile is marked non-null but is null");
      Objects.requireNonNull(entry, "entry is marked non-null but is null");
      Objects.requireNonNull(password, "password is marked non-null but is null");
      Objects.requireNonNull(functionToRead, "functionToRead is marked non-null but is null");
      return this.internalReadEntry(archiveFile, entry, password, functionToRead);
   }

   @Override
   public <R> R readEntry(@NonNull Path archiveFile, @NonNull String entry, @NonNull Function<Path, R> functionToRead) throws Exception {
      Objects.requireNonNull(archiveFile, "archiveFile is marked non-null but is null");
      Objects.requireNonNull(entry, "entry is marked non-null but is null");
      Objects.requireNonNull(functionToRead, "functionToRead is marked non-null but is null");
      return this.internalReadEntry(archiveFile, entry, null, functionToRead);
   }

   private <R> R internalReadEntry(Path archiveFile, String entry, char[] password, Function<Path, R> functionToRead) throws Exception {
      Path tempDir = Files.createTempDirectory("tempDir");

      Object var8;
      try {
         EA extractArchive = this.extractArchive(archiveFile, entry, password, tempDir);
         this.extract(extractArchive);
         Path resolve = tempDir.resolve(entry);
         var8 = functionToRead.apply(resolve);
      } finally {
         new NIOHandler().delete(tempDir);
      }

      return (R)var8;
   }

   protected abstract EA extractArchive(Path var1, String var2, char[] var3, Path var4) throws Exception;
}
