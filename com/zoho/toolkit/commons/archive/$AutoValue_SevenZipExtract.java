package com.zoho.toolkit.commons.archive;

import com.zoho.toolkit.commons.internal.Nullable;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

abstract class $AutoValue_SevenZipExtract extends SevenZipExtract {
   private final Path archiveFile;
   private final Path destination;
   private final List<String> entriesToInclude;
   private final char[] password;
   private final List<String> entriesToExclude;
   private final List<String> entriesToIncludeRecursively;
   private final List<String> entriesToExcludeRecursively;
   private final int noOfThreads;

   $AutoValue_SevenZipExtract(
      Path archiveFile,
      Path destination,
      List<String> entriesToInclude,
      @Nullable char[] password,
      List<String> entriesToExclude,
      List<String> entriesToIncludeRecursively,
      List<String> entriesToExcludeRecursively,
      int noOfThreads
   ) {
      if (archiveFile == null) {
         throw new NullPointerException("Null archiveFile");
      } else {
         this.archiveFile = archiveFile;
         if (destination == null) {
            throw new NullPointerException("Null destination");
         } else {
            this.destination = destination;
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
                        this.noOfThreads = noOfThreads;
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
   public Path destination() {
      return this.destination;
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
   public int noOfThreads() {
      return this.noOfThreads;
   }

   @Override
   public String toString() {
      return "SevenZipExtract{archiveFile="
         + this.archiveFile
         + ", destination="
         + this.destination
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
         + ", noOfThreads="
         + this.noOfThreads
         + "}";
   }

   @Override
   public boolean equals(Object o) {
      if (o == this) {
         return true;
      } else if (!(o instanceof SevenZipExtract)) {
         return false;
      } else {
         SevenZipExtract that = (SevenZipExtract)o;
         return this.archiveFile.equals(that.archiveFile())
            && this.destination.equals(that.destination())
            && this.entriesToInclude.equals(that.entriesToInclude())
            && Arrays.equals(this.password, that instanceof $AutoValue_SevenZipExtract ? (($AutoValue_SevenZipExtract)that).password : that.password())
            && this.entriesToExclude.equals(that.entriesToExclude())
            && this.entriesToIncludeRecursively.equals(that.entriesToIncludeRecursively())
            && this.entriesToExcludeRecursively.equals(that.entriesToExcludeRecursively())
            && this.noOfThreads == that.noOfThreads();
      }
   }

   @Override
   public int hashCode() {
      int h$ = 1;
      h$ *= 1000003;
      h$ ^= this.archiveFile.hashCode();
      h$ *= 1000003;
      h$ ^= this.destination.hashCode();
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
      return h$ ^ this.noOfThreads;
   }

   @Override
   public SevenZipExtract.Builder toBuilder() {
      return new $AutoValue_SevenZipExtract.Builder(this);
   }

   static class Builder extends SevenZipExtract.Builder {
      private Path archiveFile;
      private Path destination;
      private List<String> entriesToInclude;
      private char[] password;
      private List<String> entriesToExclude;
      private List<String> entriesToIncludeRecursively;
      private List<String> entriesToExcludeRecursively;
      private Integer noOfThreads;

      Builder() {
      }

      private Builder(SevenZipExtract source) {
         this.archiveFile = source.archiveFile();
         this.destination = source.destination();
         this.entriesToInclude = source.entriesToInclude();
         this.password = source.password();
         this.entriesToExclude = source.entriesToExclude();
         this.entriesToIncludeRecursively = source.entriesToIncludeRecursively();
         this.entriesToExcludeRecursively = source.entriesToExcludeRecursively();
         this.noOfThreads = source.noOfThreads();
      }

      @Override
      public SevenZipExtract.Builder archiveFile(Path archiveFile) {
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
      public SevenZipExtract.Builder destination(Path destination) {
         if (destination == null) {
            throw new NullPointerException("Null destination");
         } else {
            this.destination = destination;
            return this;
         }
      }

      @Override
      Path destination() {
         if (this.destination == null) {
            throw new IllegalStateException("Property \"destination\" has not been set");
         } else {
            return this.destination;
         }
      }

      @Override
      public SevenZipExtract.Builder entriesToInclude(List<String> entriesToInclude) {
         if (entriesToInclude == null) {
            throw new NullPointerException("Null entriesToInclude");
         } else {
            this.entriesToInclude = entriesToInclude;
            return this;
         }
      }

      @Override
      public SevenZipExtract.Builder password(char[] password) {
         this.password = password;
         return this;
      }

      @Override
      public SevenZipExtract.Builder entriesToExclude(List<String> entriesToExclude) {
         if (entriesToExclude == null) {
            throw new NullPointerException("Null entriesToExclude");
         } else {
            this.entriesToExclude = entriesToExclude;
            return this;
         }
      }

      @Override
      public SevenZipExtract.Builder entriesToIncludeRecursively(List<String> entriesToIncludeRecursively) {
         if (entriesToIncludeRecursively == null) {
            throw new NullPointerException("Null entriesToIncludeRecursively");
         } else {
            this.entriesToIncludeRecursively = entriesToIncludeRecursively;
            return this;
         }
      }

      @Override
      public SevenZipExtract.Builder entriesToExcludeRecursively(List<String> entriesToExcludeRecursively) {
         if (entriesToExcludeRecursively == null) {
            throw new NullPointerException("Null entriesToExcludeRecursively");
         } else {
            this.entriesToExcludeRecursively = entriesToExcludeRecursively;
            return this;
         }
      }

      @Override
      public SevenZipExtract.Builder noOfThreads(int noOfThreads) {
         this.noOfThreads = noOfThreads;
         return this;
      }

      @Override
      SevenZipExtract autoBuild() {
         if (this.archiveFile != null
            && this.destination != null
            && this.entriesToInclude != null
            && this.entriesToExclude != null
            && this.entriesToIncludeRecursively != null
            && this.entriesToExcludeRecursively != null
            && this.noOfThreads != null) {
            return new AutoValue_SevenZipExtract(
               this.archiveFile,
               this.destination,
               this.entriesToInclude,
               this.password,
               this.entriesToExclude,
               this.entriesToIncludeRecursively,
               this.entriesToExcludeRecursively,
               this.noOfThreads
            );
         } else {
            StringBuilder missing = new StringBuilder();
            if (this.archiveFile == null) {
               missing.append(" archiveFile");
            }

            if (this.destination == null) {
               missing.append(" destination");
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

            if (this.noOfThreads == null) {
               missing.append(" noOfThreads");
            }

            throw new IllegalStateException("Missing required properties:" + missing);
         }
      }
   }
}
