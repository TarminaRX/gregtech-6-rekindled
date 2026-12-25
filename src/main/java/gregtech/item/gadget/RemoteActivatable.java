package gregtech.item.gadget;

/** A block entity that a {@link RemoteActivatorItem} sets off from afar, such as dynamite. */
public interface RemoteActivatable {
    /** @return whether it can be set off again */
    boolean remoteActivate();
}
