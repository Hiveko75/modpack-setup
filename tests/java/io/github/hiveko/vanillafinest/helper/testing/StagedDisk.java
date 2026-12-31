package io.github.hiveko.vanillafinest.helper.testing;

import java.io.IOException;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.channels.ReadableByteChannel;
import java.nio.channels.SeekableByteChannel;
import java.nio.channels.WritableByteChannel;
import java.nio.file.AccessMode;
import java.nio.file.CopyOption;
import java.nio.file.DirectoryStream;
import java.nio.file.FileStore;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.LinkOption;
import java.nio.file.OpenOption;
import java.nio.file.Path;
import java.nio.file.PathMatcher;
import java.nio.file.WatchEvent;
import java.nio.file.WatchKey;
import java.nio.file.WatchService;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.FileAttribute;
import java.nio.file.attribute.FileAttributeView;
import java.nio.file.attribute.UserPrincipalLookupService;
import java.nio.file.spi.FileSystemProvider;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.StreamSupport;

/**
 * The real disk, with a step before each access. There a test lets something happen at exactly that moment (another program
 * saves the file, a link leads elsewhere), or lets the access fail. So nothing depends on timing, and a disk that is full
 * or a drive that is gone can be tried on every system.
 */
public final class StagedDisk extends FileSystemProvider {
    /** What is about to be done with a file. */
    public enum Access { LOOK, FOLLOW, READ, CREATE, WRITE, CLOSE, LOCK, MOVE, DELETE, FOLDER, LIST }

    @FunctionalInterface
    public interface Step {
        /** The path is the ordinary one: what the step does with it is not seen as another access. */
        void before(Access access, Path file) throws IOException;
    }

    private static final FileSystem DISK = FileSystems.getDefault();
    private final FileSystemProvider disk = DISK.provider();
    private final FileSystem system = new Staged();
    private final Step step;

    private StagedDisk(Step step) {
        this.step = step;
    }

    public static Path on(Path file, Step step) {
        return new StagedDisk(step).wrap(file);
    }

    private Path wrap(Path real) {
        return real == null ? null : new StagedPath(real);
    }

    private static Path real(Path path) {
        return path instanceof StagedPath staged ? staged.real : path;
    }

    private Path at(Access access, Path path) throws IOException {
        Path real = real(path);
        step.before(access, real);
        return real;
    }

    // ---- access

    @Override
    public SeekableByteChannel newByteChannel(Path path, Set<? extends OpenOption> how, FileAttribute<?>... with) throws IOException {
        return disk.newByteChannel(at(Access.READ, path), how, with);
    }

    @Override
    public FileChannel newFileChannel(Path path, Set<? extends OpenOption> how, FileAttribute<?>... with) throws IOException {
        Path real = at(Access.CREATE, path);
        return new StagedChannel(disk.newFileChannel(real, how, with), real);
    }

    @Override
    public DirectoryStream<Path> newDirectoryStream(Path folder, DirectoryStream.Filter<? super Path> filter) throws IOException {
        DirectoryStream<Path> files = disk.newDirectoryStream(at(Access.LIST, folder), file -> filter.accept(wrap(file)));
        return new DirectoryStream<>() {
            @Override
            public Iterator<Path> iterator() {
                return StreamSupport.stream(files.spliterator(), false).map(StagedDisk.this::wrap).iterator();
            }

            @Override
            public void close() throws IOException {
                files.close();
            }
        };
    }

    @Override
    public void createDirectory(Path folder, FileAttribute<?>... with) throws IOException {
        disk.createDirectory(at(Access.FOLDER, folder), with);
    }

    @Override
    public void delete(Path path) throws IOException {
        disk.delete(at(Access.DELETE, path));
    }

    @Override
    public void copy(Path from, Path to, CopyOption... how) {
        throw new UnsupportedOperationException();
    }

    /** The step gets the file that is replaced. */
    @Override
    public void move(Path from, Path to, CopyOption... how) throws IOException {
        disk.move(real(from), at(Access.MOVE, to), how);
    }

    @Override
    public boolean isSameFile(Path a, Path b) throws IOException {
        return disk.isSameFile(real(a), real(b));
    }

    @Override
    public boolean isHidden(Path path) throws IOException {
        return disk.isHidden(real(path));
    }

    @Override
    public FileStore getFileStore(Path path) throws IOException {
        return disk.getFileStore(real(path));
    }

    @Override
    public void checkAccess(Path path, AccessMode... modes) throws IOException {
        disk.checkAccess(at(Access.LOOK, path), modes);
    }

    @Override
    public <V extends FileAttributeView> V getFileAttributeView(Path path, Class<V> type, LinkOption... how) {
        return disk.getFileAttributeView(real(path), type, how);
    }

    @Override
    public <A extends BasicFileAttributes> A readAttributes(Path path, Class<A> type, LinkOption... how) throws IOException {
        return disk.readAttributes(at(Access.LOOK, path), type, how);
    }

    @Override
    public Map<String, Object> readAttributes(Path path, String names, LinkOption... how) throws IOException {
        return disk.readAttributes(at(Access.LOOK, path), names, how);
    }

    @Override
    public void setAttribute(Path path, String name, Object value, LinkOption... how) throws IOException {
        disk.setAttribute(real(path), name, value, how);
    }

    @Override
    public String getScheme() {
        return "staged";
    }

    @Override
    public FileSystem newFileSystem(URI uri, Map<String, ?> with) {
        throw new UnsupportedOperationException();
    }

    @Override
    public FileSystem getFileSystem(URI uri) {
        return system;
    }

    @Override
    public Path getPath(URI uri) {
        return wrap(disk.getPath(uri));
    }

    private final class Staged extends FileSystem {
        @Override
        public FileSystemProvider provider() {
            return StagedDisk.this;
        }

        @Override
        public void close() {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean isOpen() {
            return true;
        }

        @Override
        public boolean isReadOnly() {
            return false;
        }

        @Override
        public String getSeparator() {
            return DISK.getSeparator();
        }

        @Override
        public Iterable<Path> getRootDirectories() {
            return StreamSupport.stream(DISK.getRootDirectories().spliterator(), false).map(StagedDisk.this::wrap).toList();
        }

        @Override
        public Iterable<FileStore> getFileStores() {
            return List.of();
        }

        @Override
        public Set<String> supportedFileAttributeViews() {
            return DISK.supportedFileAttributeViews();
        }

        @Override
        public Path getPath(String first, String... more) {
            return wrap(DISK.getPath(first, more));
        }

        @Override
        public PathMatcher getPathMatcher(String pattern) {
            PathMatcher matcher = DISK.getPathMatcher(pattern);
            return path -> matcher.matches(real(path));
        }

        @Override
        public UserPrincipalLookupService getUserPrincipalLookupService() {
            throw new UnsupportedOperationException();
        }

        @Override
        public WatchService newWatchService() {
            throw new UnsupportedOperationException();
        }
    }

    private final class StagedPath implements Path {
        private final Path real;

        private StagedPath(Path real) {
            this.real = real;
        }

        @Override
        public FileSystem getFileSystem() {
            return system;
        }

        @Override
        public boolean isAbsolute() {
            return real.isAbsolute();
        }

        @Override
        public Path getRoot() {
            return wrap(real.getRoot());
        }

        @Override
        public Path getFileName() {
            return wrap(real.getFileName());
        }

        @Override
        public Path getParent() {
            return wrap(real.getParent());
        }

        @Override
        public int getNameCount() {
            return real.getNameCount();
        }

        @Override
        public Path getName(int index) {
            return wrap(real.getName(index));
        }

        @Override
        public Path subpath(int from, int to) {
            return wrap(real.subpath(from, to));
        }

        @Override
        public boolean startsWith(Path other) {
            return real.startsWith(real(other));
        }

        @Override
        public boolean endsWith(Path other) {
            return real.endsWith(real(other));
        }

        @Override
        public Path normalize() {
            return wrap(real.normalize());
        }

        @Override
        public Path resolve(Path other) {
            return wrap(real.resolve(real(other)));
        }

        @Override
        public Path relativize(Path other) {
            return wrap(real.relativize(real(other)));
        }

        @Override
        public URI toUri() {
            return real.toUri();
        }

        @Override
        public Path toAbsolutePath() {
            return wrap(real.toAbsolutePath());
        }

        @Override
        public Path toRealPath(LinkOption... how) throws IOException {
            return wrap(at(Access.FOLLOW, real).toRealPath(how));
        }

        @Override
        public WatchKey register(WatchService service, WatchEvent.Kind<?>[] kinds, WatchEvent.Modifier... modifiers) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int compareTo(Path other) {
            return real.compareTo(real(other));
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof StagedPath path && real.equals(path.real);
        }

        @Override
        public int hashCode() {
            return real.hashCode();
        }

        @Override
        public String toString() {
            return real.toString();
        }
    }

    /** Writes a few bytes at a time, as a system may do, so that a step can also come in the middle of a file. */
    private final class StagedChannel extends FileChannel {
        private static final int AT_ONCE = 8;
        private final FileChannel channel;
        private final Path file;

        private StagedChannel(FileChannel channel, Path file) {
            this.channel = channel;
            this.file = file;
        }

        @Override
        public int write(ByteBuffer from) throws IOException {
            step.before(Access.WRITE, file);
            ByteBuffer part = from.slice(from.position(), Math.min(AT_ONCE, from.remaining()));
            int written = channel.write(part);
            from.position(from.position() + written);
            return written;
        }

        @Override
        public FileLock tryLock(long position, long size, boolean shared) throws IOException {
            step.before(Access.LOCK, file);
            return channel.tryLock(position, size, shared);
        }

        @Override
        protected void implCloseChannel() throws IOException {
            channel.close();
            step.before(Access.CLOSE, file);
        }

        @Override
        public void force(boolean metaData) throws IOException {
            channel.force(metaData);
        }

        @Override
        public long size() throws IOException {
            return channel.size();
        }

        @Override
        public long position() throws IOException {
            return channel.position();
        }

        @Override
        public FileChannel position(long position) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int read(ByteBuffer to) {
            throw new UnsupportedOperationException();
        }

        @Override
        public long read(ByteBuffer[] to, int offset, int length) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int read(ByteBuffer to, long position) {
            throw new UnsupportedOperationException();
        }

        @Override
        public long write(ByteBuffer[] from, int offset, int length) {
            throw new UnsupportedOperationException();
        }

        @Override
        public int write(ByteBuffer from, long position) {
            throw new UnsupportedOperationException();
        }

        @Override
        public FileChannel truncate(long size) {
            throw new UnsupportedOperationException();
        }

        @Override
        public long transferTo(long position, long count, WritableByteChannel to) {
            throw new UnsupportedOperationException();
        }

        @Override
        public long transferFrom(ReadableByteChannel from, long position, long count) {
            throw new UnsupportedOperationException();
        }

        @Override
        public MappedByteBuffer map(MapMode mode, long position, long size) {
            throw new UnsupportedOperationException();
        }

        @Override
        public FileLock lock(long position, long size, boolean shared) {
            throw new UnsupportedOperationException();
        }
    }
}
