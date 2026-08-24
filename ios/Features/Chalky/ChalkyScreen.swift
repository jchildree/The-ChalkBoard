import SwiftUI

struct ChalkyScreen: View {
    @ObservedObject var vm: ChalkyViewModel

    var body: some View {
        NavigationView {
            VStack(spacing: 0) {
                ScrollViewReader { proxy in
                    ScrollView {
                        LazyVStack(alignment: .leading, spacing: 12) {
                            ForEach(vm.messages) { msg in
                                MessageBubble(message: msg)
                                    .id(msg.id)
                            }
                        }
                        .padding(.horizontal, 16)
                        .padding(.vertical, 12)
                    }
                    .onChange(of: vm.messages.count) { _ in
                        if let last = vm.messages.last {
                            withAnimation { proxy.scrollTo(last.id, anchor: .bottom) }
                        }
                    }
                }

                Divider()

                HStack(spacing: 10) {
                    TextField("Ask anything...", text: $vm.draft)
                        .font(ChalkText.body)
                        .foregroundColor(Chalk.ink)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 10)
                        .background(Chalk.inputBg)
                        .clipShape(RoundedRectangle(cornerRadius: ChalkShape.cornerMedium))
                        .overlay(
                            RoundedRectangle(cornerRadius: ChalkShape.cornerMedium)
                                .stroke(Chalk.inputBorder, lineWidth: 1)
                        )

                    Button {
                        Task { await vm.send() }
                    } label: {
                        Image(systemName: "arrow.up.circle.fill")
                            .resizable()
                            .frame(width: 36, height: 36)
                            .foregroundColor(vm.sending ? Chalk.purpleMid : Chalk.purple)
                    }
                    .disabled(vm.sending)
                    .frame(minWidth: 44, minHeight: 44)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 10)
                .background(Chalk.surface)
            }
            .navigationTitle("Chalky")
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}

private struct MessageBubble: View {
    let message: ChatMessage

    var body: some View {
        HStack {
            if message.fromUser { Spacer(minLength: 48) }
            Text(message.text)
                .font(ChalkText.body)
                .foregroundColor(message.fromUser ? .white : Chalk.ink)
                .padding(14)
                .background(message.fromUser ? Chalk.purple : Chalk.surface)
                .clipShape(RoundedRectangle(cornerRadius: ChalkShape.cornerMedium))
                .overlay(
                    RoundedRectangle(cornerRadius: ChalkShape.cornerMedium)
                        .stroke(message.fromUser ? Color.clear : Chalk.border, lineWidth: 1)
                )
            if !message.fromUser { Spacer(minLength: 48) }
        }
    }
}
