const os = require('os');

const BIG_DIGITS = {
  '0': ['█████', '█   █', '█   █', '█   █', '█████'],
  '1': ['  ██ ', ' ███ ', '  ██ ', '  ██ ', '█████'],
  '2': ['█████', '    █', '█████', '█    ', '█████'],
  '3': ['█████', '    █', '█████', '    █', '█████'],
  '4': ['█   █', '█   █', '█████', '    █', '    █'],
  '5': ['█████', '█    ', '█████', '    █', '█████'],
  '6': ['█████', '█    ', '█████', '█   █', '█████'],
  '7': ['█████', '    █', '   █ ', '  █  ', '  █  '],
  '8': ['█████', '█   █', '█████', '█   █', '█████'],
  '9': ['█████', '█   █', '█████', '    █', '█████']
};

function oscLink(url, label) {
  return `\x1b]8;;${url}\x07${label}\x1b]8;;\x07`;
}

function printBanner(ip, port, pairCode, modeNote = '') {
  const LIME = '\x1b[38;2;212;255;51m';
  const VIOLET = '\x1b[38;2;179;102;255m';
  const WHITE = '\x1b[97m';
  const MUTED = '\x1b[38;2;150;150;160m';
  const LI_BG = '\x1b[48;2;10;102;194m\x1b[97m';
  const PF_BG = '\x1b[48;2;179;102;255m\x1b[38;2;17;17;17m';
  const KEY_BG = '\x1b[48;2;24;24;28m';
  const BOLD = '\x1b[1m';
  const RST = '\x1b[0m';

  const linkedInUrl = process.env.FRIDAY_LINKEDIN || 'https://www.linkedin.com/in/santhoshraj';
  const portfolioUrl = process.env.FRIDAY_PORTFOLIO || 'https://santhoshraj.dev';
  const bigRows = [0, 1, 2, 3, 4].map((r) =>
    pairCode.split('').map((d) => BIG_DIGITS[d][r]).join('  ')
  );

  const liBadge = oscLink(linkedInUrl, `${LI_BG}${BOLD} in ${RST} ${WHITE}${BOLD}LinkedIn${RST}`);
  const pfBadge = oscLink(portfolioUrl, `${PF_BG}${BOLD} ◈ ${RST} ${VIOLET}${BOLD}Portfolio${RST}`);
  const boxRow = (text, visLen) =>
    `${VIOLET}${BOLD}  ║${RST}  ${text}${' '.repeat(Math.max(0, 60 - visLen))}${VIOLET}${BOLD}║${RST}`;
  const hostText = `Host: ${os.hostname()}  •  LAN: ${ip}:${port}`;
  const hostStyled = `${MUTED}Host:${RST} ${WHITE}${os.hostname()}${RST}  ${MUTED}•${RST}  ${MUTED}LAN:${RST} ${VIOLET}${ip}:${port}${RST}`;
  const linkVisLen = ' in  LinkedIn   •    ◈  Portfolio  (Ctrl+Click to open)'.length;

  console.log('');
  console.log(`${VIOLET}${BOLD}  ╔══════════════════════════════════════════════════════════════╗${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}  ${LIME}${BOLD}██████╗██████╗ ██╗██████╗  █████╗ ██╗   ██╗${RST}                 ${VIOLET}${BOLD}║${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}  ${LIME}${BOLD}██╔═══╝██╔══██╗██║██╔══██╗██╔══██╗╚██╗ ██╔╝${RST}                 ${VIOLET}${BOLD}║${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}  ${LIME}${BOLD}█████╗ ██████╔╝██║██║  ██║███████║ ╚████╔╝ ${RST}   ${VIOLET}${BOLD}LAPTOP OS${RST}     ${VIOLET}${BOLD}║${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}  ${LIME}${BOLD}██╔══╝ ██╔══██╗██║██║  ██║██╔══██║  ╚██╔╝  ${RST}   ${MUTED}v1.1 // 30D${RST}   ${VIOLET}${BOLD}║${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}  ${LIME}${BOLD}██║    ██║  ██║██║██████╔╝██║  ██║   ██║   ${RST}                 ${VIOLET}${BOLD}║${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}  ${LIME}${BOLD}╚═╝    ╚═╝  ╚═╝╚═╝╚═════╝ ╚═╝  ╚═╝   ╚═╝   ${RST}                 ${VIOLET}${BOLD}║${RST}`);
  console.log(`${VIOLET}${BOLD}  ╠══════════════════════════════════════════════════════════════╣${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}  ${WHITE}${BOLD}◆ WELCOME TO F.R.I.D.A.Y${RST} ${MUTED}•${RST} ${LIME}YOUR LAPTOP. YOUR RULES.${RST}        ${VIOLET}${BOLD}║${RST}`);
  console.log(boxRow(hostStyled, hostText.length));
  console.log(`${VIOLET}${BOLD}  ╠══════════════════════════════════════════════════════════════╣${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}  ${MUTED}ENTER THIS 6-DIGIT PAIRING KEY IN FRIDAY OS APP:${RST}            ${VIOLET}${BOLD}║${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}                                                              ${VIOLET}${BOLD}║${RST}`);
  for (const row of bigRows) {
    console.log(`${VIOLET}${BOLD}  ║${RST}         ${KEY_BG}  ${LIME}${BOLD}${row}${RST}${KEY_BG}  ${RST}         ${VIOLET}${BOLD}║${RST}`);
  }
  console.log(`${VIOLET}${BOLD}  ║${RST}                                                              ${VIOLET}${BOLD}║${RST}`);
  console.log(`${VIOLET}${BOLD}  ╠══════════════════════════════════════════════════════════════╣${RST}`);
  console.log(`${VIOLET}${BOLD}  ║${RST}  ${MUTED}Developed by${RST} ${LIME}${BOLD}Santhoshraj${RST}                                    ${VIOLET}${BOLD}║${RST}`);
  console.log(boxRow(`${liBadge}   ${MUTED}•${RST}   ${pfBadge}  ${MUTED}(Ctrl+Click to open)${RST}`, linkVisLen));
  console.log(`${VIOLET}${BOLD}  ╚══════════════════════════════════════════════════════════════╝${RST}`);
  if (modeNote) console.log(`  ${LIME}${modeNote}${RST}`);
  console.log('');
}

module.exports = { printBanner };
