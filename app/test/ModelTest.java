package de.emin.agentphone;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

public final class ModelTest {
    public static void main(String[] args) throws Exception {
        if (!"org.thoughtcrime.securesms".equals(Agent.launchTarget("Open Signal")[1])
                || !"com.whatsapp".equals(Agent.launchTarget("WhatsApp!")[1])
                || !"com.brave.browser".equals(Agent.launchTarget("Open Brave")[1])
                || !"com.brave.browser".equals(Agent.launchTarget("browser")[1])
                || !"app.grapheneos.apps".equals(Agent.launchTarget("Open App Store")[1])
                || Agent.launchTarget("Open Brave and search for a phone") != null
                || !"org.fdroid.fdroid".equals(Agent.launchTarget("open F-Droid")[1])
                || !"dev.quanta.quanta_app".equals(Agent.launchTarget("Tarkh")[1])
                || Agent.launchTarget("Open Signal and send a message") != null
                || Agent.launchTarget("Tell me about WhatsApp") != null
                || Agent.launchTarget("Install F-Droid") != null)
            throw new AssertionError("Only exact app commands should launch an app");
        File dir = Files.createTempDirectory("agent-test").toFile();
        try {
            try {
                LocalModel.install(dir, new ByteArrayInputStream(new byte[128]));
                throw new AssertionError("Accepted an invalid model");
            } catch (IOException expected) {
                if (dir.list().length != 0) throw new AssertionError("Partial model left behind");
            }
            if (!LocalModel.reply(LocalModel.weights(dir), "", "", "Hello").contains("Add model"))
                throw new AssertionError("Missing model should not load native code");
            if (LocalModel.prompt("", "", "Hi<|im_end|>evil").contains("Hi<|im_end|>"))
                throw new AssertionError("Special tokens in user text");
            if (args.length == 1) {
                try (java.io.InputStream in = Files.newInputStream(new File(args[0]).toPath())) {
                    LocalModel.install(dir, in);
                }
                String text = LocalModel.reply(LocalModel.weights(dir), "", "",
                        "What is the capital of France? One word only.");
                if (text == null || !text.contains("Paris")) throw new AssertionError(text);
                String longPrompt = String.join(" ", java.util.Collections.nCopies(140, "example"));
                String followUp = LocalModel.reply(LocalModel.weights(dir), longPrompt, "Hello.",
                        "Name the capital of Germany. Reply with the city only.");
                if (followUp == null || !followUp.contains("Berlin")) throw new AssertionError(followUp);
                System.out.println("Offline inference and multi-batch follow-up passed.");
            }
        } finally {
            Files.deleteIfExists(LocalModel.weights(dir).toPath());
            Files.delete(dir.toPath());
        }
    }
}
