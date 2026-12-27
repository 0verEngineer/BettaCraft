package org.overengineer.bettacraft.compat.guideme;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import guideme.Guide;
import guideme.GuideItemSettings;
import guideme.color.ConstantColor;
import guideme.compiler.PageCompiler;
import guideme.compiler.TagCompiler;
import guideme.compiler.tags.FlowTagCompiler;
import guideme.document.flow.LytFlowParent;
import guideme.document.flow.LytFlowSpan;
import guideme.libs.mdast.mdx.model.MdxJsxElementFields;
import guideme.style.TextStyle;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.overengineer.bettacraft.progression.GuideBook;

/**
 * M21.5: the handbook is registered from code (it used to be the data-driven {@code guideme_guides/guide.json}) so it can
 * bring its own tag: {@code <Small>by 0verEngineer</Small>} writes smaller, grey text, e.g. next to the title on the start
 * page. Same id ({@code bettacraft:guide}), folder ({@code guides/bettacraft/guide}) and item settings as before.
 * Client only; callers must check that GuideME is loaded.
 */
public final class GuideMEClientCompat {
    private GuideMEClientCompat() {}

    public static void register() {
        Guide.builder(GuideBook.GUIDE_ID)
                .itemSettings(new GuideItemSettings(Optional.of(Component.translatable("item.bettacraft.guide")),
                        List.of(Component.translatable("item.bettacraft.guide.tooltip").withStyle(ChatFormatting.GRAY)), Optional.empty()))
                .extension(TagCompiler.EXTENSION_POINT, new SmallTag())
                .extension(TagCompiler.EXTENSION_POINT, new SettingTag()) // M84 (F6)
                .extension(TagCompiler.EXTENSION_POINT, new IfModTag()) // M84 (F4 d)
                .extension(TagCompiler.EXTENSION_POINT, new TechTag()) // M84.1 (point 6)
                .extension(TagCompiler.EXTENSION_POINT, new NameTag())
                .build();
    }

    /** {@code <Small>text</Small>}: the text at 70 % of the body size (also inside a heading), grey. */
    static final class SmallTag extends FlowTagCompiler {
        static final float SCALE = 0.7f;
        static final int GREY = 0xFF8C8C8C;

        @Override
        public Set<String> getTagNames() {
            return Set.of("Small");
        }

        @Override
        protected void compile(PageCompiler compiler, LytFlowParent parent, MdxJsxElementFields el) {
            var span = new LytFlowSpan();
            span.setStyle(TextStyle.builder().fontScale(SCALE).color(new ConstantColor(GREY)).bold(false).build());
            parent.append(span);
            compiler.compileFlowContext(el.children(), span);
        }
    }

    /**
     * M84 (F6): {@code <Setting key="tank.maxEntities"/>}: the option by the name the config screen shows it under (italic, in the
     * reader's language); with the client option {@code handbook.technicalDetails} the key follows in grey. An unknown key shows as
     * written (GuidePagesTest checks every key of the pages).
     */
    static final class SettingTag extends FlowTagCompiler {
        @Override
        public Set<String> getTagNames() {
            return Set.of("Setting");
        }

        @Override
        protected void compile(PageCompiler compiler, LytFlowParent parent, MdxJsxElementFields el) {
            String key = el.getAttributeString("key", "");
            var setting = org.overengineer.bettacraft.config.SettingNames.find(key);
            var span = new LytFlowSpan();
            span.setStyle(TextStyle.builder().italic(true).build());
            span.append(guideme.document.flow.LytFlowText.of(setting != null ? Component.translatable(setting.translationKey()).getString() : key));
            parent.append(span);
            if (technical()) {
                var keySpan = new LytFlowSpan();
                keySpan.setStyle(TextStyle.builder().fontScale(SmallTag.SCALE).color(new ConstantColor(SmallTag.GREY)).italic(false).build());
                keySpan.append(guideme.document.flow.LytFlowText.of(" [" + key + "]"));
                parent.append(keySpan);
            }
        }

        @Override
        public void index(guideme.compiler.IndexingContext indexer, MdxJsxElementFields el, guideme.compiler.IndexingSink sink) {
            var setting = org.overengineer.bettacraft.config.SettingNames.find(el.getAttributeString("key", ""));
            if (setting != null) sink.appendText(el, Component.translatable(setting.translationKey()).getString());
        }

        static boolean technical() {
            try {
                return org.overengineer.bettacraft.config.ClientConfig.HANDBOOK_TECHNICAL.get();
            } catch (IllegalStateException e) {
                return false; // the client config is not loaded yet
            }
        }
    }

    /**
     * M84.1 (point 6): {@code <Tech>...</Tech>}: technical details (item ids, tags, data pack paths) shown and found only with the client
     * option {@code handbook.technicalDetails}; paragraphs, list items or words inside a sentence.
     */
    static final class TechTag implements TagCompiler {
        @Override
        public Set<String> getTagNames() {
            return Set.of("Tech");
        }

        @Override
        public void compileBlockContext(PageCompiler compiler, guideme.document.block.LytBlockContainer parent, guideme.libs.mdast.mdx.model.MdxJsxFlowElement el) {
            if (SettingTag.technical()) compiler.compileBlockContext(el.children(), parent);
        }

        @Override
        public void compileFlowContext(PageCompiler compiler, LytFlowParent parent, guideme.libs.mdast.mdx.model.MdxJsxTextElement el) {
            if (SettingTag.technical()) compiler.compileFlowContext(el.children(), parent);
        }

        @Override
        public void index(guideme.compiler.IndexingContext indexer, MdxJsxElementFields el, guideme.compiler.IndexingSink sink) {
            if (SettingTag.technical()) indexer.indexContent(el.children(), sink);
        }
    }

    /**
     * M84.1 (point 6): {@code <Name id="fishofthieves:earthworms"/>}: a thing of the game by its name in the reader's language (an item or
     * block, else an animal, a biome or a fluid; a thing of a mod that is not installed: its name made from the id and the mod); with the
     * client option {@code handbook.technicalDetails} the id follows in grey.
     */
    static final class NameTag extends FlowTagCompiler {
        @Override
        public Set<String> getTagNames() {
            return Set.of("Name");
        }

        static String name(String id) {
            net.minecraft.resources.ResourceLocation rl = net.minecraft.resources.ResourceLocation.tryParse(id);
            if (rl == null) return id;
            var items = net.minecraft.core.registries.BuiltInRegistries.ITEM;
            if (items.containsKey(rl)) return new net.minecraft.world.item.ItemStack(items.get(rl)).getHoverName().getString();
            var entities = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE;
            if (entities.containsKey(rl)) return entities.get(rl).getDescription().getString();
            String biome = "biome." + rl.getNamespace() + "." + rl.getPath();
            if (net.minecraft.locale.Language.getInstance().has(biome)) return Component.translatable(biome).getString();
            var fluids = net.minecraft.core.registries.BuiltInRegistries.FLUID;
            if (fluids.containsKey(rl)) {
                String key = "fluid_type." + rl.getNamespace() + "." + rl.getPath();
                if (net.minecraft.locale.Language.getInstance().has(key)) return Component.translatable(key).getString();
            }
            StringBuilder b = new StringBuilder();
            for (String w : rl.getPath().replace('/', '_').split("_")) {
                if (w.isEmpty()) continue;
                if (b.length() > 0) b.append(' ');
                b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
            }
            String mod = org.overengineer.bettacraft.platform.Platform.get().isModLoaded(rl.getNamespace()) ? null : rl.getNamespace();
            return mod == null || rl.getNamespace().equals("minecraft") ? b.toString() : b + " (" + mod + ")";
        }

        @Override
        protected void compile(PageCompiler compiler, LytFlowParent parent, MdxJsxElementFields el) {
            String id = el.getAttributeString("id", "");
            parent.append(guideme.document.flow.LytFlowText.of(name(id)));
            if (SettingTag.technical()) {
                var keySpan = new LytFlowSpan();
                keySpan.setStyle(TextStyle.builder().fontScale(SmallTag.SCALE).color(new ConstantColor(SmallTag.GREY)).build());
                keySpan.append(guideme.document.flow.LytFlowText.of(" [" + id + "]"));
                parent.append(keySpan);
            }
        }

        @Override
        public void index(guideme.compiler.IndexingContext indexer, MdxJsxElementFields el, guideme.compiler.IndexingSink sink) {
            sink.appendText(el, name(el.getAttributeString("id", "")));
        }
    }

    /**
     * M84 (F4 d): {@code <IfMod id="fishofthieves">...</IfMod>}: its content (paragraphs, list items, tables, or words inside a sentence)
     * is shown and found by the search only while that mod is installed.
     */
    static final class IfModTag implements TagCompiler {
        @Override
        public Set<String> getTagNames() {
            return Set.of("IfMod");
        }

        static boolean shown(MdxJsxElementFields el) {
            String id = el.getAttributeString("id", "");
            return !id.isEmpty() && org.overengineer.bettacraft.platform.Platform.get().isModLoaded(id);
        }

        @Override
        public void compileBlockContext(PageCompiler compiler, guideme.document.block.LytBlockContainer parent, guideme.libs.mdast.mdx.model.MdxJsxFlowElement el) {
            if (shown(el)) compiler.compileBlockContext(el.children(), parent);
        }

        @Override
        public void compileFlowContext(PageCompiler compiler, LytFlowParent parent, guideme.libs.mdast.mdx.model.MdxJsxTextElement el) {
            if (shown(el)) compiler.compileFlowContext(el.children(), parent);
        }

        @Override
        public void index(guideme.compiler.IndexingContext indexer, MdxJsxElementFields el, guideme.compiler.IndexingSink sink) {
            if (shown(el)) indexer.indexContent(el.children(), sink);
        }
    }
}
