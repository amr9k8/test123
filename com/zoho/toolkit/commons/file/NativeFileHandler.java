package com.zoho.toolkit.commons.file;

import com.zoho.toolkit.commons.OSUtil;
import com.zoho.toolkit.commons.internal.process.Exec;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.logging.Logger;
import lombok.Generated;

public class NativeFileHandler extends AbstractFileHandler {
   @Generated
   private static final Logger LOGGER = Logger.getLogger(NativeFileHandler.class.getName());

   @Override
   protected void internalCreateFileWithDirectories(Path path) {
      this.createEmptyDirectory(path.getParent());
      this.createTouchFile(path);
   }

   private void createEmptyDirectory(Path directory) {
      List<String> command = OSUtil.isWindows() ? Arrays.asList("cmd", "/c", "mkdir", name(directory)) : Arrays.asList("mkdir", "-p", name(directory));
      this.execute(command);
   }

   private void createTouchFile(Path file) {
      List<String> command = OSUtil.isWindows() ? Arrays.asList("cmd", "/c", "type", "NUL", ">", name(file)) : Arrays.asList("touch", name(file));
      this.execute(command);
   }

   @Override
   protected void internalDelete(Path path) {
      if (OSUtil.currentOS() == OSUtil.SimpleOS.Windows) {
         if (isFile(path)) {
            this.deleteWindowsFile(path);
         } else {
            if (!Files.isDirectory(path)) {
               throw new UnsupportedOperationException();
            }

            this.cleanWindowsDirectory(path);
            this.deleteWindowsDirectory(path);
         }
      } else {
         this.deleteUnixFile(path);
      }
   }

   private void deleteWindowsFile(Path path) {
      List<String> command = Arrays.asList("cmd", "/c", "del", name(path), "/Q", "/F");
      this.execute(command);
   }

   private void deleteUnixFile(Path path) {
      List<String> command = Arrays.asList("rm", "-rfv", name(path));
      this.execute(command);
   }

   @Override
   protected void internalCleanDirectory(Path directory) {
      if (OSUtil.isWindows()) {
         this.cleanWindowsDirectory(directory);
      } else {
         this.cleanUnixDirectory(directory);
      }
   }

   private void cleanWindowsDirectory(Path directory) {
      Path emptyDirectory = null;

      try {
         emptyDirectory = Files.createTempDirectory("delete");
         List<String> command = Arrays.asList("ROBOCOPY", name(emptyDirectory), name(directory), "/MIR", "/R:3");
         this.execute(command);
      } catch (IOException var7) {
         throw new UncheckedIOException(var7);
      } finally {
         if (emptyDirectory != null) {
            this.deleteWindowsDirectory(emptyDirectory);
         }
      }
   }

   private void deleteWindowsDirectory(Path path) {
      List<String> command = Arrays.asList("cmd", "/c", "RMDIR", name(path), "/S", "/Q");
      this.execute(command);
   }

   private void cleanUnixDirectory(Path directory) {
      List<String> command = Arrays.asList("bash", "-c", "rm -rvf \"" + name(directory) + "/\"*");
      this.execute(command);
   }

   @Override
   protected void internalCopy(Path source, Path destination) {
      checkExists(source);
      if (isFile(source)) {
         this.createEmptyDirectory(destination.getParent());
         if (OSUtil.isWindows()) {
            this.copyWindowsFile(source, destination);
         } else {
            this.copyUnixFile(source, destination);
         }
      } else {
         if (!Files.isDirectory(source)) {
            throw unknownFileType(source);
         }

         this.createEmptyDirectory(destination);
         if (OSUtil.isWindows()) {
            this.copyWindowsDirectory(source, destination);
         } else {
            this.copyAllFilesInUnixDirectory(source, destination);
         }
      }
   }

   private void copyWindowsDirectory(Path source, Path destination) {
      List<String> command = Arrays.asList("ROBOCOPY", name(source), name(destination), "/E", "/R:3");
      this.execute(command);
   }

   private void copyWindowsFile(Path source, Path destination) {
      List<String> command = Arrays.asList("cmd", "/c", "COPY", name(source), name(destination));
      this.execute(command);
   }

   private void copyUnixFile(Path source, Path destination) {
      List<String> command = Arrays.asList("cp", "-fv", name(source), name(destination));
      this.execute(command);
   }

   private void copyAllFilesInUnixDirectory(Path source, Path destination) {
      List<String> command = Arrays.asList("bash", "-c", "cp -rvf \"" + name(source) + "/\"* \"" + name(destination) + "/\"");
      this.execute(command);
   }

   @Override
   protected void internalMove(Path source, Path destination) {
      if (isFile(source)) {
         this.createEmptyDirectory(destination.getParent());
         if (OSUtil.isWindows()) {
            this.moveWindowsFile(source, destination);
         } else {
            this.moveUnixFile(source, destination);
         }
      } else {
         if (!Files.isDirectory(source)) {
            throw unknownFileType(source);
         }

         this.createEmptyDirectory(destination);
         if (OSUtil.isWindows()) {
            this.moveWindowsDirectory(source, destination);
            this.cleanWindowsDirectory(source);
            this.deleteWindowsDirectory(source);
         } else {
            this.moveAllFilesUnixDirectory(source, destination);
            this.deleteUnixFile(source);
         }
      }
   }

   private void moveUnixFile(Path source, Path destination) {
      List<String> command = Arrays.asList("mv", "-f", name(source), name(destination));
      this.execute(command);
   }

   private void moveAllFilesUnixDirectory(Path source, Path destination) {
      List<String> command = Arrays.asList("bash", "-c", "mv -vf \"" + name(source) + "/\"* \"" + name(destination) + "/\"");
      this.execute(command);
   }

   private void moveWindowsDirectory(Path source, Path destination) {
      List<String> command = Arrays.asList("ROBOCOPY", name(source), name(destination), "/MOVE", "/E", "/R:3");
      this.execute(command);
   }

   private void moveWindowsFile(Path source, Path destination) {
      List<String> command = Arrays.asList("cmd", "/c", "move", "/Y", name(source), name(destination));
      this.execute(command);
   }

   private void execute(List<String> command) {
      try {
         Exec.builder(command).logResult(LOGGER).logCommand(LOGGER).logContent(LOGGER).build().execute();
      } catch (Exception var3) {
         throw new RuntimeException(var3);
      }
   }
}
