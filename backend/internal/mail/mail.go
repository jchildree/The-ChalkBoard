// Package mail sends plain-text email over SMTP with STARTTLS.
package mail

import (
	"mime"
	"net"
	"net/smtp"
	"strings"
)

type SMTP struct {
	Host, Port, User, Password, To string
}

// Send emails the configured recipient.
// ponytail: net/smtp has no timeout or implicit TLS (port 465); use port 587.
func (m SMTP) Send(replyTo, subject, body string) error {
	auth := smtp.PlainAuth("", m.User, m.Password, m.Host)
	return smtp.SendMail(net.JoinHostPort(m.Host, m.Port), auth, m.User, []string{m.To},
		message(m.User, m.To, replyTo, subject, body))
}

// header strips line breaks so user text cannot add headers.
func header(s string) string {
	return strings.NewReplacer("\r", " ", "\n", " ").Replace(s)
}

func message(from, to, replyTo, subject, body string) []byte {
	body = strings.ReplaceAll(strings.ReplaceAll(body, "\r\n", "\n"), "\n", "\r\n")
	return []byte("From: " + header(from) + "\r\n" +
		"To: " + header(to) + "\r\n" +
		"Reply-To: " + header(replyTo) + "\r\n" +
		"Subject: " + mime.QEncoding.Encode("utf-8", header(subject)) + "\r\n" +
		"MIME-Version: 1.0\r\n" +
		"Content-Type: text/plain; charset=utf-8\r\n\r\n" + body)
}
