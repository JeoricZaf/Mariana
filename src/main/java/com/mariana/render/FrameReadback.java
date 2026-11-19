package com.mariana.render;

import com.badlogic.gdx.utils.Disposable;
import java.nio.FloatBuffer;
import static org.lwjgl.opengl.GL43.*;

/**
 * A GPU-to-CPU copy read back on the frame after it was issued. CPU samples then trail the drawn surface by
 * exactly one frame, as the synchronous readbacks did, without stalling the frame that issues the copy.
 */
final class FrameReadback implements Disposable {
    private final int buffer=glGenBuffers();
    private long fence;

    FrameReadback(long bytes) {
        glBindBuffer(GL_PIXEL_PACK_BUFFER,buffer);glBufferData(GL_PIXEL_PACK_BUFFER,bytes,GL_STREAM_READ);glBindBuffer(GL_PIXEL_PACK_BUFFER,0);
    }
    /** The buffer to fill (as pixel pack or shader storage) before {@link #end()}, or 0 while the last copy is unread. */
    int begin() { return fence==0?buffer:0; }
    void end() { glBindBuffer(GL_PIXEL_PACK_BUFFER,0);fence=glFenceSync(GL_SYNC_GPU_COMMANDS_COMPLETE,0); }
    /** Copies the pending copy into target, waiting for the GPU if needed; false when nothing was ready. */
    boolean collect(FloatBuffer target) {
        if(fence==0)return false;
        int status=glClientWaitSync(fence,GL_SYNC_FLUSH_COMMANDS_BIT,1_000_000_000L);
        if(status==GL_WAIT_FAILED)throw new IllegalStateException("GPU readback fence failed");
        // A GPU that is a full second behind keeps the old samples; begin() issues no new copy until this one lands.
        if(status==GL_TIMEOUT_EXPIRED)return false;
        glDeleteSync(fence);fence=0;
        glBindBuffer(GL_PIXEL_PACK_BUFFER,buffer);target.clear();glGetBufferSubData(GL_PIXEL_PACK_BUFFER,0,target);glBindBuffer(GL_PIXEL_PACK_BUFFER,0);
        return true;
    }
    @Override public void dispose() { if(fence!=0)glDeleteSync(fence);glDeleteBuffers(buffer); }
}
