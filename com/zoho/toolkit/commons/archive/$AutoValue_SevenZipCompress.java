package com.zoho.toolkit.commons.archive;

import com.zoho.toolkit.commons.internal.Nullable;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

abstract class $AutoValue_SevenZipCompress extends SevenZipCompress {
   private final Path archiveFile;
   private final Path baseDirectory;
   private final BaseDirInclusion baseDirInclusion;
   private final List<String> entriesToInclude;
   private final char[] password;
   private final List<String> entriesToExclude;
   private final List<String> entriesToIncludeRecursively;
   private final List<String> entriesToExcludeRecursively;
   private final SevenZipCompress.Method method;
   private final SevenZipCompress.Level level;
   private final int noOfThreads;
   private final int memoryPercentage;
   private final boolean encryptHeader;

   $AutoValue_SevenZipCompress(
      Path archiveFile,
      Path baseDirectory,
      BaseDirInclusion baseDirInclusion,
      List<String> entriesToInclude,
      @Nullable char[] password,
      List<String> entriesToExclude,
      List<String> entriesToIncludeRecursively,
      List<String> entriesToExcludeRecursively,
      SevenZipCompress.Method method,
      SevenZipCompress.Level level,
      int noOfThreads,
      int memoryPercentage,
      boolean encryptHeader
   ) {
      if (archiveFile == null) {
         throw new NullPointerException("Null archiveFile");
      } else {
         this.archiveFile = archiveFile;
         if (baseDirectory == null) {
            throw new NullPointerException("Null baseDirectory");
         } else {
            this.baseDirectory = baseDirectory;
            if (baseDirInclusion == null) {
               throw new NullPointerException("Null baseDirInclusion");
            } else {
               this.baseDirInclusion = baseDirInclusion;
               if (entriesToInclude == null) {
                  throw new NullPointerException("Null entriesToInclude");
               } else {
                  this.entriesToInclude = entriesToInclude;
                  this.password = password;
                  if (entriesToExclude == null) {
                     throw new NullPointerException("Null entriesToExclude");
                  } else {
                     this.entriesToExclude = entriesToExclude;
                     if (entriesToIncludeRecursively == null) {
                        throw new NullPointerException("Null entriesToIncludeRecursively");
                     } else {
                        this.entriesToIncludeRecursively = entriesToIncludeRecursively;
                        if (entriesToExcludeRecursively == null) {
                           throw new NullPointerException("Null entriesToExcludeRecursively");
                        } else {
                           this.entriesToExcludeRecursively = entriesToExcludeRecursively;
                           if (method == null) {
                              throw new NullPointerException("Null method");
                           } else {
                              this.method = method;
                              if (level == null) {
                                 throw new NullPointerException("Null level");
                              } else {
                                 this.level = level;
                                 this.noOfThreads = noOfThreads;
                                 this.memoryPercentage = memoryPercentage;
                                 this.encryptHeader = encryptHeader;
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @Override
   public Path archiveFile() {
      return this.archiveFile;
   }

   @Override
   public Path baseDirectory() {
      return this.baseDirectory;
   }

   @Override
   public BaseDirInclusion baseDirInclusion() {
      return this.baseDirInclusion;
   }

   @Override
   public List<String> entriesToInclude() {
      return this.entriesToInclude;
   }

   @Nullable
   @Override
   public char[] password() {
      return this.password;
   }

   @Override
   public List<String> entriesToExclude() {
      return this.entriesToExclude;
   }

   @Override
   public List<String> entriesToIncludeRecursively() {
      return this.entriesToIncludeRecursively;
   }

   @Override
   public List<String> entriesToExcludeRecursively() {
      return this.entriesToExcludeRecursively;
   }

   @Override
   public SevenZipCompress.Method method() {
      return this.method;
   }

   @Override
   public SevenZipCompress.Level level() {
      return this.level;
   }

   @Override
   public int noOfThreads() {
      return this.noOfThreads;
   }

   @Override
   public int memoryPercentage() {
      return this.memoryPercentage;
   }

   @Override
   public boolean encryptHeader() {
      return this.encryptHeader;
   }

   @Override
   public String toString() {
      return "SevenZipCompress{archiveFile="
         + this.archiveFile
         + ", baseDirectory="
         + this.baseDirectory
         + ", baseDirInclusion="
         + this.baseDirInclusion
         + ", entriesToInclude="
         + this.entriesToInclude
         + ", password="
         + Arrays.toString(this.password)
         + ", entriesToExclude="
         + this.entriesToExclude
         + ", entriesToIncludeRecursively="
         + this.entriesToIncludeRecursively
         + ", entriesToExcludeRecursively="
         + this.entriesToExcludeRecursively
         + ", method="
         + this.method
         + ", level="
         + this.level
         + ", noOfThreads="
         + this.noOfThreads
         + ", memoryPercentage="
         + this.memoryPercentage
         + ", encryptHeader="
         + this.encryptHeader
         + "}";
   }

   @Override
   public boolean equals(Object o) {
      if (o == this) {
         return true;
      } else if (!(o instanceof SevenZipCompress)) {
         return false;
      } else {
         SevenZipCompress that = (SevenZipCompress)o;
         return this.archiveFile.equals(that.archiveFile())
            && this.baseDirectory.equals(that.baseDirectory())
            && this.baseDirInclusion.equals(that.baseDirInclusion())
            && this.entriesToInclude.equals(that.entriesToInclude())
            && Arrays.equals(this.password, that instanceof $AutoValue_SevenZipCompress ? (($AutoValue_SevenZipCompress)that).password : that.password())
            && this.entriesToExclude.equals(that.entriesToExclude())
            && this.entriesToIncludeRecursively.equals(that.entriesToIncludeRecursively())
            && this.entriesToExcludeRecursively.equals(that.entriesToExcludeRecursively())
            && this.method.equals(that.method())
            && this.level.equals(that.level())
            && this.noOfThreads == that.noOfThreads()
            && this.memoryPercentage == that.memoryPercentage()
            && this.encryptHeader == that.encryptHeader();
      }
   }

   @Override
   public int hashCode() {
      int h$ = 1;
      h$ *= 1000003;
      h$ ^= this.archiveFile.hashCode();
      h$ *= 1000003;
      h$ ^= this.baseDirectory.hashCode();
      h$ *= 1000003;
      h$ ^= this.baseDirInclusion.hashCode();
      h$ *= 1000003;
      h$ ^= this.entriesToInclude.hashCode();
      h$ *= 1000003;
      h$ ^= Arrays.hashCode(this.password);
      h$ *= 1000003;
      h$ ^= this.entriesToExclude.hashCode();
      h$ *= 1000003;
      h$ ^= this.entriesToIncludeRecursively.hashCode();
      h$ *= 1000003;
      h$ ^= this.entriesToExcludeRecursively.hashCode();
      h$ *= 1000003;
      h$ ^= this.method.hashCode();
      h$ *= 1000003;
      h$ ^= this.level.hashCode();
      h$ *= 1000003;
      h$ ^= this.noOfThreads;
      h$ *= 1000003;
      h$ ^= this.memoryPercentage;
      h$ *= 1000003;
      return h$ ^ (this.encryptHeader ? 1231 : 1237);
   }

   @Override
   public SevenZipCompress.Builder toBuilder() {
      return new $AutoValue_SevenZipCompress.Builder(this);
   }

   static class Builder extends SevenZipCompress.Builder {
      private Path archiveFile;
      private Path baseDirectory;
      private BaseDirInclusion baseDirInclusion;
      private List<String> entriesToInclude;
      private char[] password;
      private List<String> entriesToExclude;
      private List<String> entriesToIncludeRecursively;
      private List<String> entriesToExcludeRecursively;
      private SevenZipCompress.Method method;
      private SevenZipCompress.Level level;
      private Integer noOfThreads;
      private Integer memoryPercentage;
      private Boolean encryptHeader;

      Builder() {
      }

      private Builder(SevenZipCompress source) {
         this.archiveFile = source.archiveFile();
         this.baseDirectory = source.baseDirectory();
         this.baseDirInclusion = source.baseDirInclusion();
         this.entriesToInclude = source.entriesToInclude();
         this.password = source.password();
         this.entriesToExclude = source.entriesToExclude();
         this.entriesToIncludeRecursively = source.entriesToIncludeRecursively();
         this.entriesToExcludeRecursively = source.entriesToExcludeRecursively();
         this.method = source.method();
         this.level = source.level();
         this.noOfThreads = source.noOfThreads();
         this.memoryPercentage = source.memoryPercentage();
         this.encryptHeader = source.encryptHeader();
      }

      @Override
      public SevenZipCompress.Builder archiveFile(Path archiveFile) {
         if (archiveFile == null) {
            throw new NullPointerException("Null archiveFile");
         } else {
            this.archiveFile = archiveFile;
            return this;
         }
      }

      @Override
      Path archiveFile() {
         if (this.archiveFile == null) {
            throw new IllegalStateException("Property \"archiveFile\" has not been set");
         } else {
            return this.archiveFile;
         }
      }

      @Override
      public SevenZipCompress.Builder baseDirectory(Path baseDirectory) {
         if (baseDirectory == null) {
            throw new NullPointerException("Null baseDirectory");
         } else {
            this.baseDirectory = baseDirectory;
            return this;
         }
      }

      @Override
      Path baseDirectory() {
         if (this.baseDirectory == null) {
            throw new IllegalStateException("Property \"baseDirectory\" has not been set");
         } else {
            return this.baseDirectory;
         }
      }

      @Override
      public SevenZipCompress.Builder baseDirInclusion(BaseDirInclusion baseDirInclusion) {
         if (baseDirInclusion == null) {
            throw new NullPointerException("Null baseDirInclusion");
         } else {
            this.baseDirInclusion = baseDirInclusion;
            return this;
         }
      }

      @Override
      BaseDirInclusion baseDirInclusion() {
         if (this.baseDirInclusion == null) {
            throw new IllegalStateException("Property \"baseDirInclusion\" has not been set");
         } else {
            return this.baseDirInclusion;
         }
      }

      @Override
      public SevenZipCompress.Builder entriesToInclude(List<String> entriesToInclude) {
         if (entriesToInclude == null) {
            throw new NullPointerException("Null entriesToInclude");
         } else {
            this.entriesToInclude = entriesToInclude;
            return this;
         }
      }

      @Override
      List<String> entriesToInclude() {
         if (this.entriesToInclude == null) {
            throw new IllegalStateException("Property \"entriesToInclude\" has not been set");
         } else {
            return this.entriesToInclude;
         }
      }

      @Override
      public SevenZipCompress.Builder password(@Nullable char[] password) {
         this.password = password;
         return this;
      }

      @Override
      public SevenZipCompress.Builder entriesToExclude(List<String> entriesToExclude) {
         if (entriesToExclude == null) {
            throw new NullPointerException("Null entriesToExclude");
         } else {
            this.entriesToExclude = entriesToExclude;
            return this;
         }
      }

      @Override
      public SevenZipCompress.Builder entriesToIncludeRecursively(List<String> entriesToIncludeRecursively) {
         if (entriesToIncludeRecursively == null) {
            throw new NullPointerException("Null entriesToIncludeRecursively");
         } else {
            this.entriesToIncludeRecursively = entriesToIncludeRecursively;
            return this;
         }
      }

      @Override
      List<String> entriesToIncludeRecursively() {
         if (this.entriesToIncludeRecursively == null) {
            throw new IllegalStateException("Property \"entriesToIncludeRecursively\" has not been set");
         } else {
            return this.entriesToIncludeRecursively;
         }
      }

      @Override
      public SevenZipCompress.Builder entriesToExcludeRecursively(List<String> entriesToExcludeRecursively) {
         if (entriesToExcludeRecursively == null) {
            throw new NullPointerException("Null entriesToExcludeRecursively");
         } else {
            this.entriesToExcludeRecursively = entriesToExcludeRecursively;
            return this;
         }
      }

      @Override
      public SevenZipCompress.Builder method(SevenZipCompress.Method method) {
         if (method == null) {
            throw new NullPointerException("Null method");
         } else {
            this.method = method;
            return this;
         }
      }

      @Override
      public SevenZipCompress.Builder level(SevenZipCompress.Level level) {
         if (level == null) {
            throw new NullPointerException("Null level");
         } else {
            this.level = level;
            return this;
         }
      }

      @Override
      public SevenZipCompress.Builder noOfThreads(int noOfThreads) {
         this.noOfThreads = noOfThreads;
         return this;
      }

      @Override
      public SevenZipCompress.Builder memoryPercentage(int memoryPercentage) {
         this.memoryPercentage = memoryPercentage;
         return this;
      }

      @Override
      public SevenZipCompress.Builder encryptHeader(Boolean encryptHeader) {
         if (encryptHeader == null) {
            throw new NullPointerException("Null encryptHeader");
         } else {
            this.encryptHeader = encryptHeader;
            return this;
         }
      }

      @Override
      SevenZipCompress autoBuild() {
         if (this.archiveFile != null
            && this.baseDirectory != null
            && this.baseDirInclusion != null
            && this.entriesToInclude != null
            && this.entriesToExclude != null
            && this.entriesToIncludeRecursively != null
            && this.entriesToExcludeRecursively != null
            && this.method != null
            && this.level != null
            && this.noOfThreads != null
            && this.memoryPercentage != null
            && this.encryptHeader != null) {
            return new AutoValue_SevenZipCompress(
               this.archiveFile,
               this.baseDirectory,
               this.baseDirInclusion,
               this.entriesToInclude,
               this.password,
               this.entriesToExclude,
               this.entriesToIncludeRecursively,
               this.entriesToExcludeRecursively,
               this.method,
               this.level,
               this.noOfThreads,
               this.memoryPercentage,
               this.encryptHeader
            );
         } else {
            StringBuilder missing = new StringBuilder();
            if (this.archiveFile == null) {
               missing.append(" archiveFile");
            }

            if (this.baseDirectory == null) {
               missing.append(" baseDirectory");
            }

            if (this.baseDirInclusion == null) {
               missing.append(" baseDirInclusion");
            }

            if (this.entriesToInclude == null) {
               missing.append(" entriesToInclude");
            }

            if (this.entriesToExclude == null) {
               missing.append(" entriesToExclude");
            }

            if (this.entriesToIncludeRecursively == null) {
               missing.append(" entriesToIncludeRecursively");
            }

            if (this.entriesToExcludeRecursively == null) {
               missing.append(" entriesToExcludeRecursively");
            }

            if (this.method == null) {
               missing.append(" method");
            }

            if (this.level == null) {
               missing.append(" level");
            }

            if (this.noOfThreads == null) {
               missing.append(" noOfThreads");
            }

            if (this.memoryPercentage == null) {
               missing.append(" memoryPercentage");
            }

            if (this.encryptHeader == null) {
               missing.append(" encryptHeader");
            }

            throw new IllegalStateException("Missing required properties:" + missing);
         }
      }
   }
}
