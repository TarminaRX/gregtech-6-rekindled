package gregtech.machine;

/** A block entity that a remote activator can use from afar. */
public interface RemoteControlled {
    /**
     * Only called on the server.
     *
     * @return whether the remote should remember the block. One that is gone afterwards says no
     */
    boolean activateRemotely();
}
