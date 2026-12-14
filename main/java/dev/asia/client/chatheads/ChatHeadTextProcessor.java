/*
 * Adapted from Chat Heads, Copyright (c) 2020 dzwdz.
 * This Source Code Form is subject to the Mozilla Public License, v. 2.0.
 * See ChatHeads-LICENSE.txt in the distributed resources.
 */
package dev.asia.client.chatheads;

import com.mojang.datafixers.util.Pair;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.ObjectTextContent;
import net.minecraft.text.PlainTextContent;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextVisitFactory;
import net.minecraft.text.TranslatableTextContent;
import net.minecraft.text.object.PlayerTextObjectContents;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

@SuppressWarnings("CodeBlock2Expr")
public class ChatHeadTextProcessor {
    public interface StyledTextConsumer {
        void accept(Text component, Style style);
    }

    public static void walkTree(Text component, Style currentStyle, StyledTextConsumer consumer) {
        currentStyle = component.getStyle().withParent(currentStyle);

        consumer.accept(component, currentStyle);

        for (Text sibling : component.getSiblings()) {
            walkTree(sibling, currentStyle, consumer);
        }
    }

    public static void walkTree(Text component, StyledTextConsumer consumer) {
        walkTree(component, Style.EMPTY, consumer);
    }

    public static ArrayList<Text> split(Text component) {
        ArrayList<Text> components = new ArrayList<>();

        walkTree(component, (c, cStyle) -> {
            if (c.getContent() instanceof PlainTextContent literal) {
                Style[] prevStyle = new Style[]{ cStyle };
                StringBuilder b = new StringBuilder();

                TextVisitFactory.visitFormatted(literal.string(), prevStyle[0], (index, style, cp) -> {
                    if (!style.equals(prevStyle[0])) {
                        if (!b.isEmpty())
                            components.add(Text.literal(b.toString()).setStyle(prevStyle[0]));

                        b.setLength(0);
                        prevStyle[0] = style;
                    }

                    b.appendCodePoint(cp);

                    return true;
                });

                if (!b.isEmpty())
                    components.add(Text.literal(b.toString()).setStyle(prevStyle[0]));
            } else {
                var copy = c.copyContentOnly().setStyle(cStyle);
                components.add(copy);
            }
        });

        return components;
    }

    public static Text join(List<Text> components) {
        if (components.size() == 1)
            return components.getFirst();

        Text combined = Text.empty();

        for (var c : components)
            combined.getSiblings().add(c);

        return combined;
    }

    public record FoundLiteralSequence(String text, int startIndex, int endIndex) {}

    public record FoundTranslatable(TranslatableTextContent contents, int index) {}
    @SuppressWarnings("UnnecessaryReturnStatement")
    public static void walkLiteralSequencesAndTranslatables(ArrayList<Text> components,
            Predicate<FoundLiteralSequence> literalsCallback, Predicate<FoundTranslatable> translatableCallback) {
        StringBuilder textSequence = new StringBuilder();
        int startIndex = -1;
        int endIndex = -1; // inclusive

        for (int i = 0; i < components.size(); i++) {
            var contents = components.get(i).getContent();

            if (contents instanceof PlainTextContent textContents) {
                if (startIndex == -1) {
                    startIndex = i;
                }
                endIndex = i;

                textSequence.append(textContents.string());
            } else {
                if (!textSequence.isEmpty()) {
                    if (literalsCallback.test(new FoundLiteralSequence(textSequence.toString(), startIndex, endIndex)))
                        return;
                }

                textSequence = new StringBuilder();
                startIndex = -1;

                if (contents instanceof TranslatableTextContent translatableContents) {
                    if (translatableCallback.test(new FoundTranslatable(translatableContents, i)))
                        return;
                }
            }
        }

        endIndex = components.size() - 1;

        if (!textSequence.isEmpty()) {
            if (literalsCallback.test(new FoundLiteralSequence(textSequence.toString(), startIndex, endIndex)))
                return;
        }
    }

    public static String codePointSubstring(String string, int start) {
        return string.substring(string.offsetByCodePoints(0, start));
    }

    public static String codePointSubstring(String string, int start, int end) {
        int i = string.offsetByCodePoints(0, start);
        int j = string.offsetByCodePoints(i, end - start);
        return string.substring(i, j);
    }

    @Nullable
    public static Pair<MutableText, MutableText> splitLiteral(Text literal, int i) {
        if (i == 0)
            return null;

        String text = ((PlainTextContent) literal.getContent()).string();

        String leftText  = codePointSubstring(text, 0, i);
        String rightText = codePointSubstring(text, i);

        var left  = Text.literal( leftText).setStyle(literal.getStyle());
        var right = Text.literal(rightText).setStyle(literal.getStyle());
        literal.getSiblings().forEach(right::append); // we don't use this, but might as well

        return new Pair<>(left, right);
    }

    @Nullable
    public static PlayerListEntry addChatHeadForClickTellCommand(ArrayList<Text> components, ChatHeads.PlayerNames playerInfoCache) {
        for (int i = 0; i < components.size(); i++) {
            var c = components.get(i);

            String profileName = getTellReceiver(c);
            if (profileName != null) {
                var playerInfo = playerInfoCache.get(profileName);

                if (playerInfo != null) {
                    var chatHead = ChatHeadTextProcessor.createChatHeadComponent(playerInfo, c);
                    var decorated = Text.empty().append(chatHead).append(c);
                    components.set(i, decorated);
                    return playerInfo;
                }
            }

            if (c.getContent() instanceof TranslatableTextContent translatable) {
                int finalI = i;

                var playerInfo = processTranslatableArguments(c, translatable, splitArg -> {
                    return addChatHeadForClickTellCommand(splitArg, playerInfoCache);
                }, decorated -> {
                    components.set(finalI, decorated);
                });
                if (playerInfo != null)
                    return playerInfo;
            }
        }

        return null;
    }

    @Nullable
    public static <T> T processTranslatableArguments(Text translatable, TranslatableTextContent contents, Function<ArrayList<Text>, @Nullable T> processSplitArg, Consumer<Text> processedCallback) {
        Object[] args = Arrays.copyOf(contents.getArgs(), contents.getArgs().length);
        int argsLength = Objects.equals(contents.getKey(), "chat.type.text") ? 1 : args.length;

        for (int i = 0; i < argsLength; i++) {
            if (args[i] instanceof String text) {
                args[i] = Text.literal(text);
            }

            if (args[i] instanceof Text argText) {
                var splitArg = split(argText);
                T returnValue = processSplitArg.apply(splitArg);
                if (returnValue != null) {
                    Text processedArg = join(splitArg);

                    Object[] processedArgs = Arrays.copyOf(args, args.length);
                    processedArgs[i] = processedArg;

                    var processed = Text.translatableWithFallback(contents.getKey(), contents.getFallback(), processedArgs);
                    processed.setStyle(translatable.getStyle());
                    translatable.getSiblings().forEach(processed::append); // we don't use this but might as well

                    processedCallback.accept(processed);
                    return returnValue;
                }
            }
        }

        return null;
    }

    public static PlayerListEntry addChatHeadForPlayerName(ArrayList<Text> components, ChatHeads.PlayerNames playerInfoCache) {
        PlayerListEntry[] returnValue = new PlayerListEntry[1];

        walkLiteralSequencesAndTranslatables(components, literals -> {
            ChatHeads.HeadData headData = ChatHeads.scanForPlayerName(literals.text, playerInfoCache);
            if (headData == null)
                return false;
            int codePointIndex = headData.codePointIndex();
            for (int i = literals.startIndex; i <= literals.endIndex; i++) {
                var literal = components.get(i);
                var contents = (PlainTextContent) literal.getContent();

                int codePointCount = (int) contents.string().codePoints().count();

                if (codePointIndex >= codePointCount) {
                    codePointIndex -= codePointCount;
                    continue;
                }
                var chatHead = ChatHeadTextProcessor.createChatHeadComponent(headData.player(), literal);

                Text decorated;

                var pair = splitLiteral(literal, codePointIndex);
                if (pair == null) {
                    decorated = Text.empty().append(chatHead).append(literal);
                } else {
                    var left = pair.getFirst();
                    var right = pair.getSecond();

                    decorated = Text.empty().append(left).append(chatHead).append(right);
                }

                components.set(i, decorated);
                returnValue[0] = headData.player();
                return true;
            }

            return false;
        }, foundTranslatable -> {
            var translatable = components.get(foundTranslatable.index);
            var contents = foundTranslatable.contents;

            var foundPlayerListEntry = processTranslatableArguments(translatable, contents, splitArg -> {
                return addChatHeadForPlayerName(splitArg, playerInfoCache);
            }, decorated -> {
                components.set(foundTranslatable.index, decorated);
            });
            if (foundPlayerListEntry != null) {
                returnValue[0] = foundPlayerListEntry;
                return true;
            }

            return false;
        });

        return returnValue[0];
    }

    public static boolean containsPlayerSprite(ArrayList<Text> components) {
        for (Text component : components) {
            if (component.getContent() instanceof ObjectTextContent object
                && object.contents() instanceof PlayerTextObjectContents) return true;
            if (containsPlayerSprite(splitSiblings(component))) return true;
            if (component.getContent() instanceof TranslatableTextContent translated) {
                for (Object argument : translated.getArgs()) {
                    if (argument instanceof Text text && containsPlayerSprite(split(text))) return true;
                }
            }
        }
        return false;
    }

    private static ArrayList<Text> splitSiblings(Text component) {
        ArrayList<Text> siblings = new ArrayList<>();
        for (Text sibling : component.getSiblings()) siblings.addAll(split(sibling));
        return siblings;
    }

    @Nullable
    @SuppressWarnings({"UnnecessaryLocalVariable", "ConstantValue"})
    public static String getTellReceiver(Text component) {
        if (component.getStyle().getClickEvent() instanceof ClickEvent.SuggestCommand suggest) {
            String command = suggest.command();
            if (command != null && command.startsWith("/tell ")) {
                String profileName = command.substring("/tell ".length()).trim();
                return profileName;
            }
        }

        return null;
    }

    public static MutableText createChatHeadComponent(PlayerListEntry player, Text message) {
        return ChatHeads.createHead(player, message);
    }
}
