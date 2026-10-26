package mega.privacy.android.core.nodecomponents.di

import com.google.common.truth.Truth.assertThat
import mega.privacy.android.core.nodecomponents.sheet.options.loader.ChatNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.CloudNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.FileLinkNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.FolderLinkNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.NodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.OfflineNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sheet.options.loader.ZipFileNodeOptionsNodeLoader
import mega.privacy.android.core.nodecomponents.sourcestrategy.NodeSourceStrategies
import mega.privacy.android.domain.entity.node.NodeSourceType
import mega.privacy.android.domain.node.BuiltInNodeSourcePolicies
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import org.mockito.kotlin.mock

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class NodeOptionsNodeLoaderModuleTest {

    private val cloud = CloudNodeOptionsNodeLoader(
        supportedSourceTypes = NodeOptionsNodeLoaderModule.provideCloudNodeOptionsNodeLoaderSources(),
        getNodeByIdUseCase = mock(),
    )

    private val loaders = NodeSourceStrategies(
        strategies = NodeOptionsNodeLoaderModule.provideNodeOptionsNodeLoaders(
            cloud = cloud,
            fileLink = FileLinkNodeOptionsNodeLoader(
                getPublicNodeUseCase = mock(),
                mapTypedNodeToPublicLinkUseCase = mock(),
                getNodeByIdUseCase = mock(),
            ),
            folderLink = FolderLinkNodeOptionsNodeLoader(
                getPublicNodeByIdUseCase = mock(),
                getPublicNodeFromSerializedDataUseCase = mock(),
            ),
            chat = ChatNodeOptionsNodeLoader(
                getNodeByIdUseCase = mock(),
                getChatFileUseCase = mock(),
            ),
            offline = OfflineNodeOptionsNodeLoader(
                cloudNodeOptionsNodeLoader = cloud,
                getOfflineFileInformationByIdUseCase = mock(),
                offlineTypedNodeMapper = mock(),
            ),
            zipFile = ZipFileNodeOptionsNodeLoader(
                cloudNodeOptionsNodeLoader = cloud,
                getFileByPathUseCase = mock(),
                zipFileTypedNodeMapper = mock(),
            ),
        ),
        family = "NodeOptionsNodeLoader",
    )

    /**
     * Reads the constants from the companion with reflection, so that a new built-in constant
     * without a loader fails the tests below.
     */
    fun builtInTypes(): List<NodeSourceType> =
        NodeSourceType.Companion::class.java.declaredMethods
            .filter { it.parameterCount == 0 && it.returnType == NodeSourceType::class.java }
            .map { it.invoke(NodeSourceType.Companion) as NodeSourceType }

    @Test
    fun `test that builtInTypes matches the built-in node source policies`() {
        assertThat(builtInTypes())
            .containsExactlyElementsIn(BuiltInNodeSourcePolicies.policies.map { it.type })
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("builtInTypes")
    fun `test that each built-in type resolves to the expected loader`(type: NodeSourceType) {
        val expected: Class<out NodeOptionsNodeLoader> = when (type) {
            NodeSourceType.FILE_LINK -> FileLinkNodeOptionsNodeLoader::class.java
            NodeSourceType.FOLDER_LINK -> FolderLinkNodeOptionsNodeLoader::class.java
            NodeSourceType.CHAT -> ChatNodeOptionsNodeLoader::class.java
            NodeSourceType.OFFLINE -> OfflineNodeOptionsNodeLoader::class.java
            NodeSourceType.MEDIA_PLAYER_ZIP_FILE -> ZipFileNodeOptionsNodeLoader::class.java
            else -> CloudNodeOptionsNodeLoader::class.java
        }

        assertThat(loaders[type]).isInstanceOf(expected)
    }
}
