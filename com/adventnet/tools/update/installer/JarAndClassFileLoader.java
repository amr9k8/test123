package com.adventnet.tools.update.installer;

import java.io.File;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.util.Vector;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

public class JarAndClassFileLoader extends ClassLoader {
   Vector pathFileVec = new Vector();

   public void addPathFile(File fileArg) {
      this.pathFileVec.addElement(fileArg);
   }

   public void addPathFile(ZipFile fileArg) {
      this.pathFileVec.addElement(fileArg);
   }

   protected final Class findClassFromDirectories(File localResourceDirectory, String nameArg) throws ClassNotFoundException {
      String fileName = nameArg.replace('.', '/') + ".class";
      if (!localResourceDirectory.isDirectory()) {
         localResourceDirectory = localResourceDirectory.getParentFile();
      }

      File file = new File(localResourceDirectory.getPath(), fileName);
      if (file.canRead()) {
         try {
            RandomAccessFile rda = new RandomAccessFile(file, "r");
            byte[] b = new byte[(int)rda.length()];
            rda.readFully(b);
            return this.defineClass(nameArg, b, 0, b.length);
         } catch (Throwable var7) {
            throw new ClassNotFoundException(
               PureUtils.getCorrectErrorMsg("Exception occurred when trying to define class from file \"" + file.getAbsolutePath() + '"', var7)
            );
         }
      } else {
         return null;
      }
   }

   protected final Class findClassFromJars(ZipFile zipFile, String nameArg) throws ClassNotFoundException {
      String fileName = nameArg.replace('.', '/') + ".class";
      ZipEntry zipEntry = zipFile.getEntry(fileName);
      if (zipEntry != null) {
         try {
            InputStream inpStream = zipFile.getInputStream(zipEntry);
            byte[] b = new byte[(int)zipEntry.getSize()];
            int pos = 0;

            while (true) {
               int length = inpStream.read(b, pos, b.length - pos);
               if (length <= 0) {
                  return this.defineClass(nameArg, b, 0, pos);
               }

               pos += length;
            }
         } catch (Throwable var9) {
            throw new ClassNotFoundException("Exception occurred when trying to define class \"" + nameArg + "\"." + var9.getMessage());
         }
      } else {
         return null;
      }
   }

   protected final Class findClassFromFiles(String nameArg) throws ClassNotFoundException {
      for (int i = this.pathFileVec.size() - 1; i >= 0; i--) {
         Object element = this.pathFileVec.elementAt(i);
         if (element instanceof ZipFile) {
            Class cls = this.findClassFromJars((ZipFile)element, nameArg);
            if (cls != null) {
               return cls;
            }
         } else if (element instanceof File) {
            Class cls = this.findClassFromDirectories((File)element, nameArg);
            if (cls != null) {
               return cls;
            }
         }
      }

      return null;
   }

   @Override
   public Class loadClass(String name) throws ClassNotFoundException {
      return this.loadClass(name, false);
   }

   @Override
   public Class loadClass(String name, boolean resolve) throws ClassNotFoundException {
      Class c = this.findLoadedClass(name);
      if (c == null) {
         c = this.findClassFromFiles(name);
      }

      if (c == null) {
         c = this.findSystemClass(name);
      }

      if (resolve) {
         this.resolveClass(c);
      }

      return c;
   }

   public static void main(String[] args) throws Throwable {
      if (args.length < 2) {
         ConsoleOut.println(" Usage : JarAndClassFileLoader [<jarfiles>]* <className>");
      }

      JarAndClassFileLoader jfl = new JarAndClassFileLoader();

      for (int i = 0; i < args.length - 1; i++) {
         if (new File(args[i]).exists()) {
            if (!args[i].endsWith(".jar") && !args[i].endsWith(".zip")) {
               jfl.addPathFile(new File(args[i]));
            } else {
               jfl.addPathFile(new ZipFile(args[i]));
            }
         } else {
            ConsoleOut.println(" File " + args[0] + " does not exist");
         }
      }

      Class c = jfl.loadClass(args[args.length - 1]);
      if (c != null) {
         ConsoleOut.println(" Successfully Loaded " + c.getName());
      } else {
         ConsoleOut.println(" Failed loading the class " + args[args.length - 1]);
      }
   }
}
