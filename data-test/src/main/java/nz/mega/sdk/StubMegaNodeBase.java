package nz.mega.sdk;

/**
 * Base class for in-memory {@link MegaNode} test doubles.
 * <p>
 * The SDK bindings make {@link MegaNode#copy()} package-private, so a test double in another
 * package cannot override it. This class is in the {@code nz.mega.sdk} package so that it can
 * override {@code copy()}. Without this override, the call goes to native code with a null
 * pointer and the process crashes.
 */
public abstract class StubMegaNodeBase extends MegaNode {

    protected StubMegaNodeBase() {
        super(0, false);
    }

    /**
     * Returns this node, because a test double has no native memory to copy.
     */
    @Override
    MegaNode copy() {
        return this;
    }
}
